package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.MirooAiRepository
import com.example.data.MirooRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.home.HomeScreen
import com.example.ui.home.HomeViewModel
import com.example.ui.meeting.MeetingRoomScreen
import com.example.ui.meeting.MeetingViewModel
import com.example.ui.theme.MirooTheme
import com.example.util.configureAppCheck
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {

    private var pendingDeepLinkCode = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase call
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        parseDeepLink(intent)

        setContent {
            var appLocale by remember { mutableStateOf("ar") }
            val layoutDirection = if (appLocale == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr

            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                MirooTheme {
                    MirooAppRoot(
                        appLocale = appLocale,
                        onLocaleChanged = { appLocale = it },
                        pendingMeetingCode = pendingDeepLinkCode.value,
                        onDeepLinkConsumed = { pendingDeepLinkCode.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseDeepLink(intent)
    }

    private fun parseDeepLink(intent: Intent?) {
        val data = intent?.data ?: return
        val extracted = MirooRepository.extractMeetingCode(data.toString())
        if (extracted.isNotBlank()) {
            pendingDeepLinkCode.value = extracted
        }
    }
}

@Composable
private fun MirooAppRoot(
    appLocale: String,
    onLocaleChanged: (String) -> Unit,
    pendingMeetingCode: String?,
    onDeepLinkConsumed: () -> Unit
) {
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            appLocale = appLocale,
            onToggleLocale = { onLocaleChanged(if (appLocale == "ar") "en" else "ar") },
            onAuthSuccess = { currentUser = auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedMirooApp(
                currentUserId = user.uid,
                appLocale = appLocale,
                onLocaleChanged = onLocaleChanged,
                pendingMeetingCode = pendingMeetingCode,
                onDeepLinkConsumed = onDeepLinkConsumed
            )
        }
    }
}

@Composable
private fun AuthenticatedMirooApp(
    currentUserId: String,
    appLocale: String,
    onLocaleChanged: (String) -> Unit,
    pendingMeetingCode: String?,
    onDeepLinkConsumed: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val homeViewModel: HomeViewModel = viewModel(
        key = "home_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                HomeViewModel(MirooRepository(db), currentUserId)
            }
        }
    )

    var preferredLanguage by remember { mutableStateOf("ar") }
    var activeMeetingId by remember { mutableStateOf<String?>(null) }

    // Auto-join when launched from a meeting invite link
    LaunchedEffect(pendingMeetingCode) {
        if (!pendingMeetingCode.isNullOrBlank()) {
            homeViewModel.joinMeeting(
                codeOrLink = pendingMeetingCode,
                languageCode = preferredLanguage
            ) { meetingId ->
                activeMeetingId = meetingId
                onDeepLinkConsumed()
            }
        }
    }

    val meetingId = activeMeetingId
    if (meetingId == null) {
        HomeScreen(
            viewModel = homeViewModel,
            appLocale = appLocale,
            preferredLanguage = preferredLanguage,
            onLocaleChanged = onLocaleChanged,
            onPreferredLanguageChanged = { preferredLanguage = it },
            onOpenMeeting = { id -> activeMeetingId = id },
            onSignOut = {
                signOut(
                    credentialManager = credentialManager,
                    scope = scope,
                    onSignOutComplete = { activeMeetingId = null }
                )
            }
        )
    } else {
        key(meetingId) {
            val meetingViewModel: MeetingViewModel = viewModel(
                key = "meeting_${currentUserId}_$meetingId",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                        MeetingViewModel(
                            repository = MirooRepository(db),
                            aiRepository = MirooAiRepository(),
                            meetingId = meetingId,
                            currentUserId = currentUserId,
                            initialLanguage = preferredLanguage
                        )
                    }
                }
            )
            MeetingRoomScreen(
                viewModel = meetingViewModel,
                appLocale = appLocale,
                onBack = { activeMeetingId = null }
            )
        }
    }
}
