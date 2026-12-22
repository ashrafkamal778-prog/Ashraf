package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class MeetingType(val raw: String) {
    VIDEO("VIDEO"),
    AUDIO("AUDIO");

    companion object {
        fun fromRaw(raw: String): MeetingType =
            entries.firstOrNull { it.raw == raw } ?: VIDEO
    }
}

enum class MessageSourceType(val raw: String) {
    CHAT("CHAT"),
    VOICE("VOICE"),
    WHITEBOARD("WHITEBOARD");

    companion object {
        fun fromRaw(raw: String): MessageSourceType =
            entries.firstOrNull { it.raw == raw } ?: CHAT
    }
}

enum class GameType(val raw: String) {
    TRIVIA("TRIVIA"),
    RIDDLE("RIDDLE"),
    GUESS_WORD("GUESS_WORD"),
    CHALLENGE("CHALLENGE");

    companion object {
        fun fromRaw(raw: String): GameType =
            entries.firstOrNull { it.raw == raw } ?: TRIVIA
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val preferredLanguage: String = "ar",
    val appLocale: String = "ar",
    val photoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Meeting(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val title: String = "",
    val meetingCode: String = "",
    val meetingType: String = "VIDEO",
    val status: String = "ACTIVE",
    val screenShareActive: Boolean = false,
    val screenSharerName: String? = null,
    val memberUids: List<String> = emptyList(),
    val whiteboardClearVersion: Long = 0L,
    val activeGameId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Participant(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val languageCode: String = "ar",
    val cameraEnabled: Boolean = true,
    val micEnabled: Boolean = true,
    val handRaised: Boolean = false,
    val speaking: Boolean = false,
    val score: Long = 0L,
    val photoUrl: String? = null,
    @ServerTimestamp val joinedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MeetingMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val originalText: String = "",
    val sourceLanguage: String = "ar",
    val translatedText: String? = null,
    val targetLanguage: String? = null,
    val sourceType: String = "CHAT",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WhiteboardStroke(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val colorHex: Long = 0xFF0F172A,
    val strokeWidth: Double = 4.0,
    val clearVersion: Long = 0L,
    val eraser: Boolean = false,
    val pointsFlat: List<Double> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BoardNote(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val originalText: String = "",
    val sourceLanguage: String = "ar",
    val posX: Double = 0.2,
    val posY: Double = 0.2,
    val colorHex: Long = 0xFFFEF3C7,
    val clearVersion: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GameSession(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val gameType: String = "TRIVIA",
    val status: String = "ACTIVE",
    val questionText: String = "",
    val questionLanguage: String = "ar",
    val options: List<String> = emptyList(),
    val correctIndex: Long = 0L,
    val hintText: String? = null,
    val roundNumber: Long = 1L,
    val answeredBy: List<String> = emptyList(),
    val winnerName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class GeneratedGameRound(
    val questionText: String,
    val options: List<String>,
    val correctIndex: Int,
    val hintText: String
)
