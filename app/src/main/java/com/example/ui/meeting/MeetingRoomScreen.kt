package com.example.ui.meeting

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.MessageSourceType
import com.example.ui.components.LanguagePickerSheet
import com.example.ui.components.RenameRoomDialog
import com.example.ui.components.ShareMeetingDialog
import com.example.ui.theme.EmeraldLive
import com.example.util.SpeechAndTtsManager
import kotlin.random.Random

private enum class MeetingTab(
    val icon: ImageVector,
    val labelAr: String,
    val labelEn: String,
    val tag: String
) {
    CALL(Icons.Rounded.Videocam, "المكالمة", "Call", "tab_call"),
    WHITEBOARD(Icons.Rounded.Draw, "السبورة", "Board", "tab_whiteboard"),
    TRANSLATOR(Icons.Rounded.Translate, "الترجمة", "Translate", "tab_translate"),
    GAMES(Icons.Rounded.SportsEsports, "الألعاب", "Games", "tab_games"),
}

private enum class SpeechPurpose {
    NONE, CONTINUOUS_TRANSLATE, WHITEBOARD_NOTE, CHAT_DICTATE
}

@Composable
fun MeetingRoomScreen(
    viewModel: MeetingViewModel,
    appLocale: String,
    onBack: () -> Unit
) {
    val isAr = appLocale == "ar"
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val meeting by viewModel.meeting.collectAsStateWithLifecycle()
    val participants by viewModel.participants.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val strokes by viewModel.strokes.collectAsStateWithLifecycle()
    val boardNotes by viewModel.boardNotes.collectAsStateWithLifecycle()
    val games by viewModel.games.collectAsStateWithLifecycle()
    val myLanguage by viewModel.myLanguage.collectAsStateWithLifecycle()
    val partnerLanguage by viewModel.partnerLanguage.collectAsStateWithLifecycle()
    val cameraEnabled by viewModel.cameraEnabled.collectAsStateWithLifecycle()
    val micEnabled by viewModel.micEnabled.collectAsStateWithLifecycle()
    val handRaised by viewModel.handRaised.collectAsStateWithLifecycle()
    val autoTranslateEnabled by viewModel.autoTranslateEnabled.collectAsStateWithLifecycle()
    val translatedNotes by viewModel.translatedNotes.collectAsStateWithLifecycle()
    val translatedMessages by viewModel.translatedMessages.collectAsStateWithLifecycle()
    val liveTurns by viewModel.liveTurns.collectAsStateWithLifecycle()
    val isTranslating by viewModel.isTranslating.collectAsStateWithLifecycle()
    val isGeneratingGame by viewModel.isGeneratingGame.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val speechManager = remember { SpeechAndTtsManager(context) }
    val isListening by speechManager.isListening.collectAsStateWithLifecycle()
    val partialSpeech by speechManager.partialText.collectAsStateWithLifecycle()
    val speechError by speechManager.speechError.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(MeetingTab.CALL) }
    var speechPurpose by remember { mutableStateOf(SpeechPurpose.NONE) }
    var showShareDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showMyLangSheet by remember { mutableStateOf(false) }
    var showPartnerLangSheet by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { speechManager.release() }
    }

    BackHandler {
        speechManager.stopListening()
        onBack()
    }

    LaunchedEffect(statusBanner) {
        statusBanner?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearBanner()
        }
    }

    LaunchedEffect(speechError) {
        speechError?.let {
            snackbarHostState.showSnackbar(it)
            speechManager.clearError()
        }
    }

    // Runtime permission launchers
    var pendingSpeechAction by remember { mutableStateOf<SpeechPurpose?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val purpose = pendingSpeechAction
            pendingSpeechAction = null
            when (purpose) {
                SpeechPurpose.CONTINUOUS_TRANSLATE -> {
                    speechPurpose = SpeechPurpose.CONTINUOUS_TRANSLATE
                    speechManager.startListening(myLanguage, continuous = true) { text ->
                        viewModel.handleLiveSpokenUtterance(text) { translated, targetLang ->
                            speechManager.speak(translated, targetLang)
                        }
                    }
                }
                SpeechPurpose.WHITEBOARD_NOTE -> {
                    speechPurpose = SpeechPurpose.WHITEBOARD_NOTE
                    speechManager.startListening(myLanguage, continuous = false) { text ->
                        viewModel.addBoardNote(
                            text = text,
                            colorHex = 0xFFFEF3C7.toInt(),
                            posX = Random.nextDouble(0.12, 0.48),
                            posY = Random.nextDouble(0.12, 0.52)
                        )
                        speechPurpose = SpeechPurpose.NONE
                    }
                }
                SpeechPurpose.CHAT_DICTATE -> {
                    speechPurpose = SpeechPurpose.CHAT_DICTATE
                    speechManager.startListening(myLanguage, continuous = false) { text ->
                        viewModel.sendChatMessage(text, MessageSourceType.VOICE)
                        speechPurpose = SpeechPurpose.NONE
                    }
                }
                else -> viewModel.toggleMic(permissionGranted = true)
            }
        } else {
            pendingSpeechAction = null
            viewModel.toggleMic(permissionGranted = false)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.toggleCamera(permissionGranted = granted)
    }

    fun requestAudioAndRun(purpose: SpeechPurpose) {
        val hasPerm = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            when (purpose) {
                SpeechPurpose.CONTINUOUS_TRANSLATE -> {
                    speechPurpose = SpeechPurpose.CONTINUOUS_TRANSLATE
                    speechManager.startListening(myLanguage, continuous = true) { text ->
                        viewModel.handleLiveSpokenUtterance(text) { translated, targetLang ->
                            speechManager.speak(translated, targetLang)
                        }
                    }
                }
                SpeechPurpose.WHITEBOARD_NOTE -> {
                    speechPurpose = SpeechPurpose.WHITEBOARD_NOTE
                    speechManager.startListening(myLanguage, continuous = false) { text ->
                        viewModel.addBoardNote(
                            text = text,
                            colorHex = 0xFFFEF3C7.toInt(),
                            posX = Random.nextDouble(0.12, 0.48),
                            posY = Random.nextDouble(0.12, 0.52)
                        )
                        speechPurpose = SpeechPurpose.NONE
                    }
                }
                SpeechPurpose.CHAT_DICTATE -> {
                    speechPurpose = SpeechPurpose.CHAT_DICTATE
                    speechManager.startListening(myLanguage, continuous = false) { text ->
                        viewModel.sendChatMessage(text, MessageSourceType.VOICE)
                        speechPurpose = SpeechPurpose.NONE
                    }
                }
                SpeechPurpose.NONE -> Unit
            }
        } else {
            pendingSpeechAction = purpose
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val liveCaption = liveTurns.firstOrNull()?.translatedText
        ?: partialSpeech.takeIf { it.isNotBlank() }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            speechManager.stopListening()
                            onBack()
                        },
                        modifier = Modifier.testTag("meeting_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = if (isAr) "رجوع" else "Back"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = meeting?.title ?: (if (isAr) "اجتماع ميروو" else "Miroo Meeting"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AllInclusive,
                                contentDescription = null,
                                tint = EmeraldLive,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${participants.size} • ${if (isAr) "غرفة ثابتة مجانية" else "Permanent • Free"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldLive
                            )
                        }
                    }
                    if (meeting?.hostId == viewModel.currentUserId) {
                        IconButton(
                            onClick = { showRenameDialog = true },
                            modifier = Modifier.testTag("meeting_rename_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = if (isAr) "تغيير اسم الغرفة" else "Rename room",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = { showShareDialog = true },
                        modifier = Modifier.testTag("meeting_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = if (isAr) "مشاركة الرابط" else "Share link",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val useRail = maxWidth >= 600.dp

            val contentSlot: @Composable (Modifier) -> Unit = { contentMod ->
                when (activeTab) {
                    MeetingTab.CALL -> CallStageTab(
                        meeting = meeting,
                        participants = participants,
                        currentUserId = viewModel.currentUserId,
                        cameraEnabled = cameraEnabled,
                        micEnabled = micEnabled,
                        handRaised = handRaised,
                        liveCaption = liveCaption,
                        isAr = isAr,
                        onToggleCamera = {
                            val hasCam = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasCam || cameraEnabled) {
                                viewModel.toggleCamera(permissionGranted = true)
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        onToggleMic = {
                            val hasMic = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasMic || micEnabled) {
                                viewModel.toggleMic(permissionGranted = true)
                            } else {
                                pendingSpeechAction = SpeechPurpose.NONE
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        onToggleHand = viewModel::toggleHandRaised,
                        onToggleScreenShare = viewModel::toggleScreenShare,
                        onLeave = {
                            speechManager.stopListening()
                            onBack()
                        },
                        modifier = contentMod
                    )
                    MeetingTab.WHITEBOARD -> WhiteboardTab(
                        strokes = strokes,
                        notes = boardNotes,
                        translatedNotes = translatedNotes,
                        clearVersion = meeting?.whiteboardClearVersion ?: 0L,
                        currentUserId = viewModel.currentUserId,
                        myLanguage = myLanguage,
                        autoTranslateEnabled = autoTranslateEnabled,
                        isListeningForNote = isListening && speechPurpose == SpeechPurpose.WHITEBOARD_NOTE,
                        partialSpeechText = if (speechPurpose == SpeechPurpose.WHITEBOARD_NOTE) partialSpeech else "",
                        isAr = isAr,
                        onToggleAutoTranslate = viewModel::toggleAutoTranslate,
                        onCommitStroke = viewModel::addWhiteboardStroke,
                        onUndo = viewModel::undoLastMyStroke,
                        onClear = viewModel::clearWhiteboard,
                        onAddNote = viewModel::addBoardNote,
                        onDeleteNote = viewModel::deleteBoardNote,
                        onRequestNoteTranslation = viewModel::ensureNoteTranslated,
                        onStartVoiceNote = { requestAudioAndRun(SpeechPurpose.WHITEBOARD_NOTE) },
                        onStopVoiceNote = {
                            speechManager.stopListening()
                            speechPurpose = SpeechPurpose.NONE
                        },
                        modifier = contentMod
                    )
                    MeetingTab.TRANSLATOR -> TranslatorChatTab(
                        messages = messages,
                        translatedMessages = translatedMessages,
                        liveTurns = liveTurns,
                        currentUserId = viewModel.currentUserId,
                        myLanguage = myLanguage,
                        partnerLanguage = partnerLanguage,
                        isContinuousListening = isListening && speechPurpose == SpeechPurpose.CONTINUOUS_TRANSLATE,
                        isTranslating = isTranslating,
                        partialSpeechText = if (speechPurpose == SpeechPurpose.CONTINUOUS_TRANSLATE) partialSpeech else "",
                        isAr = isAr,
                        onPickMyLanguage = { showMyLangSheet = true },
                        onPickPartnerLanguage = { showPartnerLangSheet = true },
                        onSwapLanguages = {
                            val oldMy = myLanguage
                            val oldPartner = partnerLanguage
                            viewModel.setMyLanguage(oldPartner)
                            viewModel.setPartnerLanguage(oldMy)
                        },
                        onToggleContinuousTranslator = {
                            if (isListening && speechPurpose == SpeechPurpose.CONTINUOUS_TRANSLATE) {
                                speechManager.stopListening()
                                speechPurpose = SpeechPurpose.NONE
                            } else {
                                requestAudioAndRun(SpeechPurpose.CONTINUOUS_TRANSLATE)
                            }
                        },
                        onSpeakText = { text, lang -> speechManager.speak(text, lang) },
                        onSendMessage = viewModel::sendChatMessage,
                        onDictateChat = { requestAudioAndRun(SpeechPurpose.CHAT_DICTATE) },
                        onRequestMessageTranslation = viewModel::ensureMessageTranslated,
                        modifier = contentMod
                    )
                    MeetingTab.GAMES -> GamesLoungeTab(
                        games = games,
                        participants = participants,
                        currentUserId = viewModel.currentUserId,
                        isGenerating = isGeneratingGame,
                        isAr = isAr,
                        onLaunchGame = viewModel::launchNewGame,
                        onSubmitAnswer = viewModel::submitAnswer,
                        modifier = contentMod
                    )
                }
            }

            if (useRail) {
                Row(modifier = Modifier.fillMaxSize()) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        Spacer(Modifier.weight(0.2f))
                        MeetingTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = { Icon(tab.icon, contentDescription = null) },
                                label = { Text(if (isAr) tab.labelAr else tab.labelEn) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                    contentSlot(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(top = 8.dp)
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    contentSlot(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    )
                    NavigationBar(tonalElevation = 4.dp) {
                        MeetingTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = { Icon(tab.icon, contentDescription = null) },
                                label = {
                                    Text(
                                        text = if (isAr) tab.labelAr else tab.labelEn,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showShareDialog) {
        ShareMeetingDialog(
            meetingTitle = meeting?.title ?: "Miroo Meeting",
            meetingCode = meeting?.meetingCode ?: viewModel.meetingId,
            isAr = isAr,
            onDismiss = { showShareDialog = false }
        )
    }

    if (showRenameDialog) {
        RenameRoomDialog(
            currentTitle = meeting?.title.orEmpty(),
            isAr = isAr,
            onConfirm = { newName -> viewModel.renameMeeting(newName) },
            onDismiss = { showRenameDialog = false }
        )
    }

    if (showMyLangSheet) {
        LanguagePickerSheet(
            title = if (isAr) "اختر لغتك" else "Select Your Language",
            selectedCode = myLanguage,
            isAr = isAr,
            onSelect = { viewModel.setMyLanguage(it.code) },
            onDismiss = { showMyLangSheet = false }
        )
    }

    if (showPartnerLangSheet) {
        LanguagePickerSheet(
            title = if (isAr) "لغة الطرف الآخر" else "Select Listener's Language",
            selectedCode = partnerLanguage,
            isAr = isAr,
            onSelect = { viewModel.setPartnerLanguage(it.code) },
            onDismiss = { showPartnerLangSheet = false }
        )
    }
}
