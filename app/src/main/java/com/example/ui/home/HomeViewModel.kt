package com.example.ui.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Meeting
import com.example.data.MeetingType
import com.example.data.MirooRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "HomeVM"

class HomeViewModel(
    private val repository: MirooRepository,
    private val currentUserId: String
) : ViewModel() {

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing profile", firestoreError ?: error)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val meetingsState: StateFlow<UiState<List<Meeting>>> = repository.observeMyMeetings(currentUserId)
        .map<List<Meeting>, UiState<List<Meeting>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing meetings", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load meetings"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile()
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun setPreferredLanguage(languageCode: String) {
        viewModelScope.launch {
            val res = repository.updateUserPreferences(preferredLanguage = languageCode)
            if (res.isFailure) {
                _feedbackMessage.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun setAppLocale(locale: String) {
        viewModelScope.launch {
            val res = repository.updateUserPreferences(appLocale = locale)
            if (res.isFailure) {
                _feedbackMessage.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun createMeeting(
        title: String,
        meetingType: MeetingType,
        languageCode: String,
        onCreated: (String) -> Unit
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createMeeting(
                title = title,
                meetingType = meetingType,
                hostLanguage = languageCode
            )
            _isBusy.value = false
            result.onSuccess { meeting ->
                onCreated(meeting.id)
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Failed to create meeting"
            }
        }
    }

    fun renameMeeting(meetingId: String, newTitle: String) {
        viewModelScope.launch {
            val res = repository.renameMeeting(meetingId, newTitle)
            if (res.isFailure) {
                _feedbackMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to rename room"
            }
        }
    }

    fun joinMeeting(
        codeOrLink: String,
        languageCode: String,
        onJoined: (String) -> Unit
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.joinMeetingByCode(codeOrLink, languageCode)
            _isBusy.value = false
            result.onSuccess { meetingId ->
                onJoined(meetingId)
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Meeting not found or unavailable"
            }
        }
    }
}
