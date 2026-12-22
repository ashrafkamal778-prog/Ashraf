package com.example.data

import android.util.Log
import com.example.util.SupportedLanguages
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "MirooAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class MirooAiRepository {

    // Fast translation model for near-instant voice calls & whiteboard notes
    private val fastTranslatePrimary by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
                maxOutputTokens = 1024
            }
        )
    }

    private val translateQualityFallback by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
                maxOutputTokens = 2048
            }
        )
    }

    // Structured JSON schema for multiplayer game rounds
    private val gameRoundSchema = Schema.obj(
        properties = mapOf(
            "questionText" to Schema.string(description = "Engaging question, riddle, clue, or challenge prompt"),
            "options" to Schema.array(
                items = Schema.string(),
                description = "Exactly 4 concise answer choices"
            ),
            "correctIndex" to Schema.integer(description = "Zero-based index (0 to 3) of the correct answer"),
            "hintText" to Schema.string(description = "A short, helpful clue that does not give away the answer")
        )
    )

    private fun gameModelConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = gameRoundSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryGameModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = gameModelConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackGameModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = gameModelConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    /**
     * Translates spoken or written text accurately and naturally for live calls, chat, and whiteboard notes.
     */
    suspend fun translateText(
        text: String,
        sourceLanguageCode: String,
        targetLanguageCode: String
    ): Result<String> {
        val clean = text.trim()
        if (clean.isEmpty()) return Result.success("")
        if (SupportedLanguages.isSameBaseLanguage(sourceLanguageCode, targetLanguageCode)) {
            return Result.success(clean)
        }
        val sourceLang = SupportedLanguages.byCode(sourceLanguageCode)
        val targetLang = SupportedLanguages.byCode(targetLanguageCode)

        val prompt = """
            Translate the following message naturally and accurately from ${sourceLang.englishName} (${sourceLang.code}) to ${targetLang.englishName} (${targetLang.code}).
            Preserve tone, intent, and conversational phrasing suitable for live speech.
            Return ONLY the translated text with no quotes, no preamble, and no explanation.

            Message:
            $clean
        """.trimIndent()

        return try {
            val result = runWithFallback(
                primary = fastTranslatePrimary,
                fallback = translateQualityFallback
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    chunk.text?.let { buffer.append(it) }
                }
                buffer.toString().trim()
            }
            if (result.isBlank()) {
                Result.failure(IllegalStateException("Empty translation returned"))
            } else {
                Result.success(result)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Translation timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Translation failed", e)
            Result.failure(e)
        }
    }

    /**
     * Generates a fresh interactive multiplayer game round using structured JSON output.
     */
    suspend fun generateGameRound(
        gameType: GameType,
        languageCode: String,
        roundNumber: Int
    ): Result<GeneratedGameRound> {
        val lang = SupportedLanguages.byCode(languageCode)
        val modeInstructions = when (gameType) {
            GameType.TRIVIA -> "Create a fun, surprising general-knowledge trivia question (science, geography, culture, history, or tech)."
            GameType.RIDDLE -> "Create a clever, family-friendly brain-teaser riddle."
            GameType.GUESS_WORD -> "Describe a famous everyday object, landmark, food, or profession with clues without naming it, and ask players to guess it."
            GameType.CHALLENGE -> "Create a quick logic, math, or wordplay speed challenge suitable for a live team video call."
        }
        val prompt = """
            $modeInstructions
            Language: Write the question, all 4 options, and the hint strictly in ${lang.englishName} (${lang.nativeName}).
            Difficulty: Friendly and entertaining for an international group call (Round #$roundNumber).
            Provide exactly 4 distinct answer choices and set correctIndex (0-3) accurately.
        """.trimIndent()

        return try {
            val jsonString = runWithFallback(
                primary = primaryGameModel,
                fallback = fallbackGameModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    chunk.text?.let { buffer.append(it) }
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Empty game JSON returned"))
            }
            val json = JSONObject(jsonString)
            val questionText = json.getString("questionText")
            val optionsArray = json.getJSONArray("options")
            val options = (0 until optionsArray.length()).map { optionsArray.getString(it) }
            val correctIndex = json.optInt("correctIndex", 0).coerceIn(0, (options.size - 1).coerceAtLeast(0))
            val hintText = json.optString("hintText", "")
            if (options.size < 2) {
                return Result.failure(IllegalStateException("Game round returned fewer than 2 options"))
            }
            Result.success(
                GeneratedGameRound(
                    questionText = questionText,
                    options = options,
                    correctIndex = correctIndex,
                    hintText = hintText
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Game generation timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Game generation failed", e)
            Result.failure(e)
        }
    }
}
