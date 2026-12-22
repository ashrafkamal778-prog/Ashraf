package com.example.ui.meeting

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BoardNote
import com.example.data.GameSession
import com.example.data.GameType
import com.example.data.Meeting
import com.example.data.MeetingMessage
import com.example.data.MessageSourceType
import com.example.data.MirooAiRepository
import com.example.data.MirooRepository
import com.example.data.Participant
import com.example.data.WhiteboardStroke
import com.example.util.SupportedLanguages
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "MeetingVM"

data class LiveTranslationTurn(
    val id: Long,
    val originalText: String,
    val translatedText: String,
    val sourceLang: String,
    val targetLang: String
)

class MeetingViewModel(
    private val repository: MirooRepository,
    private val aiRepository: MirooAiRepository,
    val meetingId: String,
    val currentUserId: String,
    initialLanguage: String
) : ViewModel() {

    val meeting: StateFlow<Meeting?> = repository.observeMeeting(meetingId)
        .catch { e -> handleStreamError("meeting", e); emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val participants: StateFlow<List<Participant>> = repository.observeParticipants(meetingId)
        .catch { e -> handleStreamError("participants", e); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val messages: StateFlow<List<MeetingMessage>> = repository.observeMessages(meetingId)
        .catch { e -> handleStreamError("messages", e); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val strokes: StateFlow<List<WhiteboardStroke>> = repository.observeStrokes(meetingId)
        .catch { e -> handleStreamError("strokes", e); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val boardNotes: StateFlow<List<BoardNote>> = repository.observeBoardNotes(meetingId)
        .catch { e -> handleStreamError("boardNotes", e); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val games: StateFlow<List<GameSession>> = repository.observeGames(meetingId)
        .catch { e -> handleStreamError("games", e); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _myLanguage = MutableStateFlow(initialLanguage)
    val myLanguage: StateFlow<String> = _myLanguage.asStateFlow()

    private val _partnerLanguage = MutableStateFlow(
        if (SupportedLanguages.isSameBaseLanguage(initialLanguage, "ar")) "en-US" else "ar"
    )
    val partnerLanguage: StateFlow<String> = _partnerLanguage.asStateFlow()

    private val _cameraEnabled = MutableStateFlow(true)
    val cameraEnabled: StateFlow<Boolean> = _cameraEnabled.asStateFlow()

    private val _micEnabled = MutableStateFlow(true)
    val micEnabled: StateFlow<Boolean> = _micEnabled.asStateFlow()

    private val _handRaised = MutableStateFlow(false)
    val handRaised: StateFlow<Boolean> = _handRaised.asStateFlow()

    private val _autoTranslateEnabled = MutableStateFlow(true)
    val autoTranslateEnabled: StateFlow<Boolean> = _autoTranslateEnabled.asStateFlow()

    private val _translatedNotes = MutableStateFlow<Map<String, String>>(emptyMap())
    val translatedNotes: StateFlow<Map<String, String>> = _translatedNotes.asStateFlow()

    private val _translatedMessages = MutableStateFlow<Map<String, String>>(emptyMap())
    val translatedMessages: StateFlow<Map<String, String>> = _translatedMessages.asStateFlow()

    private val _liveTurns = MutableStateFlow<List<LiveTranslationTurn>>(emptyList())
    val liveTurns: StateFlow<List<LiveTranslationTurn>> = _liveTurns.asStateFlow()

    private val _isTranslating = MutableStateFlow(false)
    val isTranslating: StateFlow<Boolean> = _isTranslating.asStateFlow()

    private val _isGeneratingGame = MutableStateFlow(false)
    val isGeneratingGame: StateFlow<Boolean> = _isGeneratingGame.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val inFlightNoteTranslations = mutableSetOf<String>()
    private val inFlightMsgTranslations = mutableSetOf<String>()
    private var turnCounter = 0L

    init {
        viewModelScope.launch {
            repository.joinAsParticipant(
                meetingId = meetingId,
                languageCode = initialLanguage,
                cameraEnabled = true,
                micEnabled = true
            )
        }
    }

    private fun handleStreamError(stream: String, error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(TAG, "Stream error on $stream", firestoreError ?: error)
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun setMyLanguage(code: String) {
        _myLanguage.value = code
        _translatedNotes.value = emptyMap()
        _translatedMessages.value = emptyMap()
        inFlightNoteTranslations.clear()
        inFlightMsgTranslations.clear()
        viewModelScope.launch {
            repository.updateMyParticipantState(meetingId = meetingId, languageCode = code)
            repository.updateUserPreferences(preferredLanguage = code)
        }
    }

    fun setPartnerLanguage(code: String) {
        _partnerLanguage.value = code
    }

    fun toggleAutoTranslate() {
        _autoTranslateEnabled.value = !_autoTranslateEnabled.value
    }

    fun toggleCamera(permissionGranted: Boolean) {
        val next = if (!permissionGranted) false else !_cameraEnabled.value
        _cameraEnabled.value = next
        viewModelScope.launch {
            repository.updateMyParticipantState(meetingId = meetingId, cameraEnabled = next)
        }
    }

    fun toggleMic(permissionGranted: Boolean) {
        val next = if (!permissionGranted) false else !_micEnabled.value
        _micEnabled.value = next
        viewModelScope.launch {
            repository.updateMyParticipantState(meetingId = meetingId, micEnabled = next)
        }
    }

    fun toggleHandRaised() {
        val next = !_handRaised.value
        _handRaised.value = next
        viewModelScope.launch {
            repository.updateMyParticipantState(meetingId = meetingId, handRaised = next)
        }
    }

    fun toggleScreenShare() {
        val current = meeting.value?.screenShareActive ?: false
        viewModelScope.launch {
            val res = repository.setScreenShare(meetingId, !current)
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun renameMeeting(newTitle: String) {
        viewModelScope.launch {
            val res = repository.renameMeeting(meetingId, newTitle)
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun endMeetingForAll(onEnded: () -> Unit) {
        viewModelScope.launch {
            repository.endMeeting(meetingId)
            onEnded()
        }
    }

    // --- Live Voice Translation & Speech-to-Text ---
    fun handleLiveSpokenUtterance(
        spokenText: String,
        sourceLang: String = _myLanguage.value,
        targetLang: String = _partnerLanguage.value,
        onSpeakTranslation: (String, String) -> Unit
    ) {
        val clean = spokenText.trim()
        if (clean.isEmpty()) return

        viewModelScope.launch {
            _isTranslating.value = true
            repository.updateMyParticipantState(meetingId = meetingId, speaking = true)
            val translationRes = aiRepository.translateText(clean, sourceLang, targetLang)
            _isTranslating.value = false
            repository.updateMyParticipantState(meetingId = meetingId, speaking = false)

            translationRes.onSuccess { translated ->
                turnCounter += 1
                val turn = LiveTranslationTurn(
                    id = turnCounter,
                    originalText = clean,
                    translatedText = translated,
                    sourceLang = sourceLang,
                    targetLang = targetLang
                )
                _liveTurns.update { (listOf(turn) + it).take(30) }
                onSpeakTranslation(translated, targetLang)
                repository.sendMessage(
                    meetingId = meetingId,
                    originalText = clean,
                    sourceLanguage = sourceLang,
                    sourceType = MessageSourceType.VOICE,
                    translatedText = translated,
                    targetLanguage = targetLang
                )
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Translation failed"
                // Still share original transcript so nothing is lost
                repository.sendMessage(
                    meetingId = meetingId,
                    originalText = clean,
                    sourceLanguage = sourceLang,
                    sourceType = MessageSourceType.VOICE
                )
            }
        }
    }

    // --- Chat ---
    fun sendChatMessage(text: String, sourceType: MessageSourceType = MessageSourceType.CHAT) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val sourceLang = _myLanguage.value
        val targetLang = _partnerLanguage.value
        viewModelScope.launch {
            val translated = if (_autoTranslateEnabled.value) {
                aiRepository.translateText(clean, sourceLang, targetLang).getOrNull()
            } else null
            val res = repository.sendMessage(
                meetingId = meetingId,
                originalText = clean,
                sourceLanguage = sourceLang,
                sourceType = sourceType,
                translatedText = translated,
                targetLanguage = if (translated != null) targetLang else null
            )
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun ensureMessageTranslated(message: MeetingMessage) {
        if (!_autoTranslateEnabled.value) return
        val viewerLang = _myLanguage.value
        if (SupportedLanguages.isSameBaseLanguage(message.sourceLanguage, viewerLang)) return
        if (_translatedMessages.value.containsKey(message.id)) return
        if (message.targetLanguage != null &&
            SupportedLanguages.isSameBaseLanguage(message.targetLanguage, viewerLang) &&
            !message.translatedText.isNullOrBlank()
        ) {
            _translatedMessages.update { it + (message.id to message.translatedText) }
            return
        }
        val key = "${message.id}_$viewerLang"
        if (!inFlightMsgTranslations.add(key)) return
        viewModelScope.launch {
            aiRepository.translateText(message.originalText, message.sourceLanguage, viewerLang)
                .onSuccess { translated ->
                    _translatedMessages.update { it + (message.id to translated) }
                }
        }
    }

    // --- Whiteboard ---
    fun addWhiteboardStroke(
        colorHex: Int,
        strokeWidth: Float,
        eraser: Boolean,
        pointsFlat: List<Double>
    ) {
        val clearVersion = meeting.value?.whiteboardClearVersion ?: 0L
        viewModelScope.launch {
            repository.addStroke(
                meetingId = meetingId,
                colorHex = colorHex,
                strokeWidth = strokeWidth,
                clearVersion = clearVersion,
                eraser = eraser,
                pointsFlat = pointsFlat
            )
        }
    }

    fun undoLastMyStroke() {
        val clearVersion = meeting.value?.whiteboardClearVersion ?: 0L
        val lastMine = strokes.value.lastOrNull {
            it.authorId == currentUserId && it.clearVersion == clearVersion
        } ?: return
        viewModelScope.launch {
            repository.deleteStroke(meetingId, lastMine.id)
        }
    }

    fun clearWhiteboard() {
        val nextVersion = (meeting.value?.whiteboardClearVersion ?: 0L) + 1L
        viewModelScope.launch {
            repository.clearWhiteboard(meetingId, nextVersion)
        }
    }

    fun addBoardNote(text: String, colorHex: Int, posX: Double, posY: Double) {
        val clearVersion = meeting.value?.whiteboardClearVersion ?: 0L
        viewModelScope.launch {
            val res = repository.addBoardNote(
                meetingId = meetingId,
                originalText = text,
                sourceLanguage = _myLanguage.value,
                posX = posX,
                posY = posY,
                colorHex = colorHex,
                clearVersion = clearVersion
            )
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun deleteBoardNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteBoardNote(meetingId, noteId)
        }
    }

    fun ensureNoteTranslated(note: BoardNote) {
        val viewerLang = _myLanguage.value
        if (!_autoTranslateEnabled.value) return
        if (SupportedLanguages.isSameBaseLanguage(note.sourceLanguage, viewerLang)) return
        if (_translatedNotes.value.containsKey(note.id)) return
        val key = "${note.id}_$viewerLang"
        if (!inFlightNoteTranslations.add(key)) return
        viewModelScope.launch {
            aiRepository.translateText(note.originalText, note.sourceLanguage, viewerLang)
                .onSuccess { translated ->
                    _translatedNotes.update { it + (note.id to translated) }
                }
        }
    }

    // --- Interactive Games ---
    fun launchNewGame(gameType: GameType) {
        if (_isGeneratingGame.value) return
        val nextRound = (games.value.firstOrNull()?.roundNumber?.toInt() ?: 0) + 1
        viewModelScope.launch {
            _isGeneratingGame.value = true
            val genRes = aiRepository.generateGameRound(
                gameType = gameType,
                languageCode = _myLanguage.value,
                roundNumber = nextRound
            )
            genRes.onSuccess { round ->
                val saveRes = repository.createGameRound(
                    meetingId = meetingId,
                    gameType = gameType,
                    languageCode = _myLanguage.value,
                    round = round,
                    roundNumber = nextRound
                )
                if (saveRes.isFailure) {
                    _statusBanner.value = saveRes.exceptionOrNull()?.localizedMessage
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to generate game round"
            }
            _isGeneratingGame.value = false
        }
    }

    fun submitAnswer(game: GameSession, selectedIndex: Int, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val res = repository.submitGameAnswer(meetingId, game, selectedIndex)
            res.onSuccess { isCorrect ->
                onResult(isCorrect)
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage
            }
        }
    }
}
