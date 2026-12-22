package com.example.data

import android.content.Context
import com.example.R
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.random.Random

class MirooRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun currentDisplayName(): String =
        auth.currentUser?.displayName?.takeIf { it.isNotBlank() }?.take(80)
            ?: auth.currentUser?.email?.substringBefore("@")?.take(80)
            ?: "Miroo User"

    // --- User Profile ---
    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        if (userId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        preferredLanguage: String = "ar",
        appLocale: String = "ar"
    ): Result<Unit> = runMutation(OperationType.CREATE, "users/${auth.currentUser?.uid ?: "unauth"}") {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        val existing = docRef.get().await()
        if (!existing.exists()) {
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "displayName" to currentDisplayName(),
                "preferredLanguage" to preferredLanguage.take(16),
                "appLocale" to if (appLocale == "en") "en" else "ar",
                "photoUrl" to auth.currentUser?.photoUrl?.toString()?.take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
        }
    }

    suspend fun updateUserPreferences(
        displayName: String? = null,
        preferredLanguage: String? = null,
        appLocale: String? = null
    ): Result<Unit> = runMutation(OperationType.UPDATE, "users/${auth.currentUser?.uid ?: "unauth"}") {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        val updates = mutableMapOf<String, Any?>(
            "updatedAt" to FieldValue.serverTimestamp()
        )
        displayName?.trim()?.takeIf { it.isNotEmpty() }?.let {
            updates["displayName"] = it.take(80)
        }
        preferredLanguage?.takeIf { it.length in 2..16 }?.let {
            updates["preferredLanguage"] = it
        }
        appLocale?.takeIf { it == "ar" || it == "en" }?.let {
            updates["appLocale"] = it
        }
        docRef.update(updates.filterValues { it != null }).await()
    }

    // --- Meetings ---
    fun observeMyMeetings(userId: String): Flow<List<Meeting>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("meetings")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Meeting::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, "meetings", userId)
                    throw error
                }
        )
    }

    suspend fun createMeeting(
        title: String,
        meetingType: MeetingType,
        hostLanguage: String
    ): Result<Meeting> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val code = generateMeetingCode()
        val docPath = "meetings/$code"
        return try {
            val cleanTitle = title.trim().ifBlank {
                if (meetingType == MeetingType.VIDEO) "اجتماع ميروو" else "مكالمة صوتية"
            }.take(100)
            val hostName = currentDisplayName()
            val payload = mapOf(
                "hostId" to uid,
                "hostName" to hostName,
                "title" to cleanTitle,
                "meetingCode" to code,
                "meetingType" to meetingType.raw,
                "status" to "ACTIVE",
                "screenShareActive" to false,
                "memberUids" to listOf(uid),
                "whiteboardClearVersion" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("meetings").document(code).set(payload).await()
            joinAsParticipant(
                meetingId = code,
                languageCode = hostLanguage,
                cameraEnabled = meetingType == MeetingType.VIDEO,
                micEnabled = true
            )
            Result.success(
                Meeting(
                    id = code,
                    hostId = uid,
                    hostName = hostName,
                    title = cleanTitle,
                    meetingCode = code,
                    meetingType = meetingType.raw,
                    status = "ACTIVE",
                    memberUids = listOf(uid)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinMeetingByCode(
        rawCodeOrLink: String,
        languageCode: String
    ): Result<String> {
        val code = extractMeetingCode(rawCodeOrLink)
        if (code.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid meeting link or code"))
        }
        val docPath = "meetings/$code"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("meetings").document(code)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                return Result.failure(NoSuchElementException("Meeting not found"))
            }
            val meeting = snapshot.toObject(Meeting::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Meeting data invalid"))
            if (meeting.status != "ACTIVE") {
                return Result.failure(IllegalStateException("Meeting has already ended"))
            }
            if (uid !in meeting.memberUids) {
                val updatedMembers = (meeting.memberUids + uid).distinct()
                if (updatedMembers.size > 50) {
                    return Result.failure(IllegalStateException("Meeting room is full (50 participants)"))
                }
                docRef.update(
                    mapOf(
                        "memberUids" to updatedMembers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            joinAsParticipant(
                meetingId = code,
                languageCode = languageCode,
                cameraEnabled = meeting.meetingType == MeetingType.VIDEO.raw,
                micEnabled = true
            )
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeMeeting(meetingId: String): Flow<Meeting?> = flow {
        val path = "meetings/$meetingId"
        val uid = requireUserId()
        emitAll(
            db.collection("meetings").document(meetingId)
                .snapshots()
                .map { it.toObject(Meeting::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    suspend fun setScreenShare(meetingId: String, active: Boolean): Result<Unit> =
        runMutation(OperationType.UPDATE, "meetings/$meetingId") {
            requireUserId()
            val updates = mutableMapOf<String, Any?>(
                "screenShareActive" to active,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (active) {
                updates["screenSharerName"] = currentDisplayName()
            }
            db.collection("meetings").document(meetingId)
                .update(updates.filterValues { it != null }).await()
        }

    suspend fun clearWhiteboard(meetingId: String, newVersion: Long): Result<Unit> =
        runMutation(OperationType.UPDATE, "meetings/$meetingId") {
            requireUserId()
            db.collection("meetings").document(meetingId)
                .update(
                    mapOf(
                        "whiteboardClearVersion" to newVersion,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }

    suspend fun renameMeeting(meetingId: String, newTitle: String): Result<Unit> =
        runMutation(OperationType.UPDATE, "meetings/$meetingId") {
            requireUserId()
            val clean = newTitle.trim().take(100)
            require(clean.isNotEmpty()) { "Room name cannot be empty" }
            db.collection("meetings").document(meetingId)
                .update(
                    mapOf(
                        "title" to clean,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }

    suspend fun endMeeting(meetingId: String): Result<Unit> =
        runMutation(OperationType.UPDATE, "meetings/$meetingId") {
            requireUserId()
            db.collection("meetings").document(meetingId)
                .update(
                    mapOf(
                        "status" to "ENDED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }

    // --- Participants ---
    fun observeParticipants(meetingId: String): Flow<List<Participant>> = flow {
        val uid = requireUserId()
        val path = "meetings/$meetingId/participants"
        emitAll(
            db.collection("meetings").document(meetingId)
                .collection("participants")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Participant::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.score }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun joinAsParticipant(
        meetingId: String,
        languageCode: String,
        cameraEnabled: Boolean,
        micEnabled: Boolean
    ): Result<Unit> = runMutation(
        OperationType.WRITE,
        "meetings/$meetingId/participants/${auth.currentUser?.uid ?: "unauth"}"
    ) {
        val uid = requireUserId()
        val docRef = db.collection("meetings").document(meetingId)
            .collection("participants").document(uid)
        val existing = docRef.get().await()
        if (!existing.exists()) {
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "displayName" to currentDisplayName(),
                "languageCode" to languageCode.take(16),
                "cameraEnabled" to cameraEnabled,
                "micEnabled" to micEnabled,
                "handRaised" to false,
                "speaking" to false,
                "score" to 0L,
                "photoUrl" to auth.currentUser?.photoUrl?.toString()?.take(500),
                "joinedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
        } else {
            docRef.update(
                mapOf(
                    "languageCode" to languageCode.take(16),
                    "cameraEnabled" to cameraEnabled,
                    "micEnabled" to micEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun updateMyParticipantState(
        meetingId: String,
        cameraEnabled: Boolean? = null,
        micEnabled: Boolean? = null,
        handRaised: Boolean? = null,
        speaking: Boolean? = null,
        languageCode: String? = null,
        scoreIncrement: Long? = null
    ): Result<Unit> = runMutation(
        OperationType.UPDATE,
        "meetings/$meetingId/participants/${auth.currentUser?.uid ?: "unauth"}"
    ) {
        val uid = requireUserId()
        val updates = mutableMapOf<String, Any?>(
            "updatedAt" to FieldValue.serverTimestamp()
        )
        cameraEnabled?.let { updates["cameraEnabled"] = it }
        micEnabled?.let { updates["micEnabled"] = it }
        handRaised?.let { updates["handRaised"] = it }
        speaking?.let { updates["speaking"] = it }
        languageCode?.takeIf { it.length in 2..16 }?.let { updates["languageCode"] = it }
        if (scoreIncrement != null && scoreIncrement > 0L) {
            updates["score"] = FieldValue.increment(scoreIncrement)
        }
        db.collection("meetings").document(meetingId)
            .collection("participants").document(uid)
            .update(updates.filterValues { it != null })
            .await()
    }

    // --- Messages & Voice Transcripts ---
    fun observeMessages(meetingId: String): Flow<List<MeetingMessage>> = flow {
        val uid = requireUserId()
        val path = "meetings/$meetingId/messages"
        emitAll(
            db.collection("meetings").document(meetingId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MeetingMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun sendMessage(
        meetingId: String,
        originalText: String,
        sourceLanguage: String,
        sourceType: MessageSourceType,
        translatedText: String? = null,
        targetLanguage: String? = null
    ): Result<Unit> = runMutation(OperationType.CREATE, "meetings/$meetingId/messages") {
        val uid = requireUserId()
        val cleanText = originalText.trim().take(2000)
        require(cleanText.isNotEmpty()) { "Message text cannot be blank" }
        val msgId = "m_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val payload = mutableMapOf<String, Any?>(
            "senderId" to uid,
            "senderName" to currentDisplayName(),
            "originalText" to cleanText,
            "sourceLanguage" to sourceLanguage.take(16),
            "translatedText" to translatedText?.take(2000)?.takeIf { it.isNotBlank() },
            "targetLanguage" to targetLanguage?.take(16)?.takeIf { it.isNotBlank() },
            "sourceType" to sourceType.raw,
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        db.collection("meetings").document(meetingId)
            .collection("messages").document(msgId)
            .set(payload)
            .await()
    }

    // --- Shared Whiteboard Strokes ---
    fun observeStrokes(meetingId: String): Flow<List<WhiteboardStroke>> = flow {
        val uid = requireUserId()
        val path = "meetings/$meetingId/strokes"
        emitAll(
            db.collection("meetings").document(meetingId)
                .collection("strokes")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(250)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(WhiteboardStroke::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun addStroke(
        meetingId: String,
        colorHex: Int,
        strokeWidth: Float,
        clearVersion: Long,
        eraser: Boolean,
        pointsFlat: List<Double>
    ): Result<Unit> = runMutation(OperationType.CREATE, "meetings/$meetingId/strokes") {
        val uid = requireUserId()
        val boundedPoints = pointsFlat.take(1000).map { it.coerceIn(0.0, 1.0) }
        require(boundedPoints.size >= 2) { "Stroke needs at least 2 coordinates" }
        val strokeId = "s_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val payload = mapOf(
            "authorId" to uid,
            "colorHex" to colorHex.toLong(),
            "strokeWidth" to strokeWidth.toDouble().coerceIn(1.0, 40.0),
            "clearVersion" to clearVersion,
            "eraser" to eraser,
            "pointsFlat" to boundedPoints,
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("meetings").document(meetingId)
            .collection("strokes").document(strokeId)
            .set(payload)
            .await()
    }

    suspend fun deleteStroke(meetingId: String, strokeId: String): Result<Unit> =
        runMutation(OperationType.DELETE, "meetings/$meetingId/strokes/$strokeId") {
            requireUserId()
            db.collection("meetings").document(meetingId)
                .collection("strokes").document(strokeId)
                .delete()
                .await()
        }

    // --- Whiteboard Auto-Translated Notes ---
    fun observeBoardNotes(meetingId: String): Flow<List<BoardNote>> = flow {
        val uid = requireUserId()
        val path = "meetings/$meetingId/boardNotes"
        emitAll(
            db.collection("meetings").document(meetingId)
                .collection("boardNotes")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(60)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(BoardNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun addBoardNote(
        meetingId: String,
        originalText: String,
        sourceLanguage: String,
        posX: Double,
        posY: Double,
        colorHex: Int,
        clearVersion: Long
    ): Result<Unit> = runMutation(OperationType.CREATE, "meetings/$meetingId/boardNotes") {
        val uid = requireUserId()
        val cleanText = originalText.trim().take(500)
        require(cleanText.isNotEmpty()) { "Note text cannot be blank" }
        val noteId = "n_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val payload = mapOf(
            "authorId" to uid,
            "authorName" to currentDisplayName(),
            "originalText" to cleanText,
            "sourceLanguage" to sourceLanguage.take(16),
            "posX" to posX.coerceIn(0.05, 0.85),
            "posY" to posY.coerceIn(0.05, 0.85),
            "colorHex" to colorHex.toLong(),
            "clearVersion" to clearVersion,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("meetings").document(meetingId)
            .collection("boardNotes").document(noteId)
            .set(payload)
            .await()
    }

    suspend fun deleteBoardNote(meetingId: String, noteId: String): Result<Unit> =
        runMutation(OperationType.DELETE, "meetings/$meetingId/boardNotes/$noteId") {
            requireUserId()
            db.collection("meetings").document(meetingId)
                .collection("boardNotes").document(noteId)
                .delete()
                .await()
        }

    // --- Interactive Games ---
    fun observeGames(meetingId: String): Flow<List<GameSession>> = flow {
        val uid = requireUserId()
        val path = "meetings/$meetingId/games"
        emitAll(
            db.collection("meetings").document(meetingId)
                .collection("games")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(10)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(GameSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun createGameRound(
        meetingId: String,
        gameType: GameType,
        languageCode: String,
        round: GeneratedGameRound,
        roundNumber: Int
    ): Result<String> {
        val path = "meetings/$meetingId/games"
        return try {
            val uid = requireUserId()
            val gameId = "g_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val cleanOptions = round.options.take(6).map { it.trim().ifBlank { "-" }.take(120) }
            val safeCorrectIndex = round.correctIndex.coerceIn(0, (cleanOptions.size - 1).coerceAtLeast(0))
            val payload = mutableMapOf<String, Any?>(
                "hostId" to uid,
                "gameType" to gameType.raw,
                "status" to "ACTIVE",
                "questionText" to round.questionText.trim().take(500),
                "questionLanguage" to languageCode.take(16),
                "options" to cleanOptions,
                "correctIndex" to safeCorrectIndex.toLong(),
                "hintText" to round.hintText.trim().take(250).takeIf { it.isNotBlank() },
                "roundNumber" to roundNumber.coerceIn(1, 100).toLong(),
                "answeredBy" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("meetings").document(meetingId)
                .collection("games").document(gameId)
                .set(payload)
                .await()
            db.collection("meetings").document(meetingId)
                .update(
                    mapOf(
                        "activeGameId" to gameId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(gameId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitGameAnswer(
        meetingId: String,
        game: GameSession,
        selectedIndex: Int
    ): Result<Boolean> {
        val path = "meetings/$meetingId/games/${game.id}"
        return try {
            val uid = requireUserId()
            if (game.status != "ACTIVE" || uid in game.answeredBy) {
                return Result.success(false)
            }
            val isCorrect = selectedIndex == game.correctIndex.toInt()
            val updatedAnswered = (game.answeredBy + uid).distinct()
            val updates = mutableMapOf<String, Any?>(
                "answeredBy" to updatedAnswered,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isCorrect) {
                updates["winnerName"] = currentDisplayName()
                updates["status"] = "FINISHED"
            }
            db.collection("meetings").document(meetingId)
                .collection("games").document(game.id)
                .update(updates.filterValues { it != null })
                .await()
            if (isCorrect) {
                updateMyParticipantState(meetingId = meetingId, scoreIncrement = 10L)
            }
            Result.success(isCorrect)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Helpers ---
    private suspend fun runMutation(
        op: OperationType,
        path: String,
        block: suspend () -> Unit
    ): Result<Unit> = try {
        block()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, path)
        Result.failure(e)
    }

    private fun logStreamError(
        error: Throwable,
        op: OperationType,
        path: String,
        ownerUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == ownerUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    companion object {
        fun generateMeetingCode(): String {
            val chars = "abcdefghjkmnpqrstuvwxyz23456789"
            val p1 = (1..3).map { chars[Random.nextInt(chars.length)] }.joinToString("")
            val p2 = (1..4).map { chars[Random.nextInt(chars.length)] }.joinToString("")
            return "miroo-$p1-$p2"
        }

        fun extractMeetingCode(input: String): String {
            val trimmed = input.trim().lowercase()
            val afterJoin = when {
                "/join/" in trimmed -> trimmed.substringAfter("/join/").substringBefore("?").substringBefore("/")
                trimmed.startsWith("miroo://join/") -> trimmed.removePrefix("miroo://join/").substringBefore("?")
                else -> trimmed
            }
            return afterJoin.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.take(40)
        }

        fun buildShareLink(meetingCode: String): String =
            "https://miroo.app/join/$meetingCode"
    }
}
