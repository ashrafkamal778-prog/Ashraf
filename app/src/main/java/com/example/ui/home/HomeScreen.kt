package com.example.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.Meeting
import com.example.data.MeetingType
import com.example.data.UiState
import com.example.ui.components.LanguagePickerSheet
import com.example.ui.components.RenameRoomDialog
import com.example.ui.components.ShareMeetingDialog
import com.example.ui.components.UserAvatar
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.TealGlow
import com.example.ui.theme.TealSecondary
import com.example.util.SupportedLanguages
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    appLocale: String,
    preferredLanguage: String,
    onLocaleChanged: (String) -> Unit,
    onPreferredLanguageChanged: (String) -> Unit,
    onOpenMeeting: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val isAr = appLocale == "ar"
    val user = Firebase.auth.currentUser
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val meetingsState by viewModel.meetingsState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showCreateDialog by remember { mutableStateOf<MeetingType?>(null) }
    var showJoinDialog by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var shareTargetMeeting by remember { mutableStateOf<Meeting?>(null) }
    var renameTargetMeeting by remember { mutableStateOf<Meeting?>(null) }

    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }

    val currentLang = SupportedLanguages.byCode(preferredLanguage)
    val displayName = profile?.displayName?.ifBlank { null }
        ?: user?.displayName?.ifBlank { null }
        ?: user?.email?.substringBefore("@")
        ?: "Miroo"

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val roomColumns = if (maxWidth >= 600.dp) 2 else 1

            LazyVerticalGrid(
                columns = GridCells.Fixed(roomColumns),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            name = displayName,
                            photoUrl = profile?.photoUrl ?: user?.photoUrl?.toString(),
                            size = 44.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isAr) "أهلاً، $displayName" else "Hi, $displayName",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.AllInclusive,
                                    contentDescription = null,
                                    tint = EmeraldLive,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (isAr) "غرف دائمة • رابط ثابت مجاني" else "Permanent Rooms • Free Fixed Link",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldLive,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clickable {
                                    val next = if (isAr) "en" else "ar"
                                    onLocaleChanged(next)
                                    viewModel.setAppLocale(next)
                                }
                                .testTag("home_locale_toggle")
                        ) {
                            Text(
                                text = if (isAr) "EN" else "عربي",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = if (isAr) "تسجيل الخروج" else "Sign out",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Hero Banner with Miroo gold logo aesthetic
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Card(
                        shape = RoundedCornerShape(26.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (roomColumns == 2) 136.dp else 160.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Image(
                                painter = painterResource(id = R.drawable.img_miroo_logo_banner),
                                contentDescription = if (isAr) "شعار ميروو" else "Miroo banner",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(Color(0xDD0C1326), Color(0x550C1326))
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isAr) "أنشئ غرفتك الدائمة مرة واحدة" else "Create Your Permanent Room Once",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color(0xFFF3D58D),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isAr) "أرسل الرابط مرة واحدة وادخلوا في أي وقت مع ترجمة وسبورة ذكية"
                                    else "Share the link once and rejoin anytime with live translation & smart board",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.White.copy(alpha = 0.16f),
                                    modifier = Modifier
                                        .clickable { showLanguageSheet = true }
                                        .testTag("home_language_chip")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Translate,
                                            contentDescription = null,
                                            tint = TealGlow,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "${currentLang.flag} ${currentLang.nativeName}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isBusy) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                        )
                    }
                }

                // Quick Actions Row
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        QuickActionCard(
                            icon = Icons.Rounded.Videocam,
                            title = if (isAr) "غرفة فيديو ثابتة" else "Video Room",
                            subtitle = if (isAr) "رابط دائم" else "Fixed link",
                            containerColor = IndigoPrimary,
                            contentColor = Color.White,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("create_video_meeting_button"),
                            onClick = { showCreateDialog = MeetingType.VIDEO }
                        )
                        QuickActionCard(
                            icon = Icons.Rounded.Call,
                            title = if (isAr) "غرفة صوت ثابتة" else "Audio Room",
                            subtitle = if (isAr) "خفيفة ودائمة" else "Voice room",
                            containerColor = TealSecondary,
                            contentColor = Color.White,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("create_audio_meeting_button"),
                            onClick = { showCreateDialog = MeetingType.AUDIO }
                        )
                        QuickActionCard(
                            icon = Icons.Rounded.Link,
                            title = if (isAr) "دخول بالرابط" else "Join Link",
                            subtitle = if (isAr) "أدخل الرمز" else "Enter code",
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("join_meeting_button"),
                            onClick = { showJoinDialog = true }
                        )
                    }
                }

                // Meetings Section Header
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isAr) "غرفك الثابتة" else "Your Permanent Rooms",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (meetingsState is UiState.Success) {
                            val count = (meetingsState as UiState.Success<List<Meeting>>).data.size
                            Text(
                                text = "$count",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                when (val state = meetingsState) {
                    is UiState.Loading -> {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    is UiState.Error -> {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.message,
                                    modifier = Modifier.padding(16.dp),
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                    is UiState.Success -> {
                        if (state.data.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 1.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(28.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Videocam,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                        Text(
                                            text = if (isAr) "لا توجد غرف بعد" else "No rooms yet",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (isAr) "أنشئ غرفة باسم مخصص، وأرسل رابطها الثابت مرة واحدة فقط للدخول دائماً."
                                            else "Create a named room and share its permanent link just once to rejoin anytime.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(state.data, key = { it.id }) { meeting ->
                                val isHost = meeting.hostId == user?.uid
                                MeetingListCard(
                                    meeting = meeting,
                                    isHost = isHost,
                                    isAr = isAr,
                                    onJoin = { onOpenMeeting(meeting.id) },
                                    onShare = { shareTargetMeeting = meeting },
                                    onRename = { renameTargetMeeting = meeting }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Create permanent room dialog
    showCreateDialog?.let { type ->
        var title by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = null },
            title = {
                Text(
                    text = if (type == MeetingType.VIDEO) {
                        if (isAr) "إنشاء غرفة فيديو ثابتة" else "New Permanent Video Room"
                    } else {
                        if (isAr) "إنشاء غرفة صوت ثابتة" else "New Permanent Audio Room"
                    },
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isAr) "الغرفة ثابتة برابط لا يتغير — سمِّ الغرفة كما تحب وادخل في أي وقت!"
                        else "This room keeps a permanent link — name it anything and enter anytime!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = title,
                        onValueChange = { if (it.length <= 100) title = it },
                        label = { Text(if (isAr) "اسم الغرفة" else "Room name") },
                        placeholder = {
                            Text(if (isAr) "مثال: غرفة العائلة / فريق العمل" else "e.g. Family Room / Work Sync")
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("meeting_title_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCreateDialog = null
                        viewModel.createMeeting(
                            title = title,
                            meetingType = type,
                            languageCode = preferredLanguage,
                            onCreated = onOpenMeeting
                        )
                    },
                    modifier = Modifier.testTag("confirm_create_meeting_button")
                ) {
                    Text(if (isAr) "إنشاء ودخول" else "Create & Join")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = null }) {
                    Text(if (isAr) "إلغاء" else "Cancel")
                }
            }
        )
    }

    // Join meeting dialog
    if (showJoinDialog) {
        var codeInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoinDialog = false },
            title = {
                Text(
                    text = if (isAr) "الدخول عبر الرابط الثابت" else "Join via Permanent Link",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it },
                    label = { Text(if (isAr) "الرابط أو رمز الغرفة" else "Room link or code") },
                    placeholder = { Text("miroo-abc-1234") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_code_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = codeInput.trim()
                        if (trimmed.isNotEmpty()) {
                            showJoinDialog = false
                            viewModel.joinMeeting(
                                codeOrLink = trimmed,
                                languageCode = preferredLanguage,
                                onJoined = onOpenMeeting
                            )
                        }
                    },
                    enabled = codeInput.isNotBlank(),
                    modifier = Modifier.testTag("confirm_join_meeting_button")
                ) {
                    Text(if (isAr) "دخول" else "Join")
                }
            },
            dismissButton = {
                TextButton(onClick = { showJoinDialog = false }) {
                    Text(if (isAr) "إلغاء" else "Cancel")
                }
            }
        )
    }

    if (showLanguageSheet) {
        LanguagePickerSheet(
            title = if (isAr) "اختر لغتك الأساسية للترجمة والصوت" else "Select Your Spoken & Translation Language",
            selectedCode = preferredLanguage,
            isAr = isAr,
            onSelect = { lang ->
                onPreferredLanguageChanged(lang.code)
                viewModel.setPreferredLanguage(lang.code)
            },
            onDismiss = { showLanguageSheet = false }
        )
    }

    shareTargetMeeting?.let { meeting ->
        ShareMeetingDialog(
            meetingTitle = meeting.title,
            meetingCode = meeting.meetingCode,
            isAr = isAr,
            onDismiss = { shareTargetMeeting = null }
        )
    }

    renameTargetMeeting?.let { meeting ->
        RenameRoomDialog(
            currentTitle = meeting.title,
            isAr = isAr,
            onConfirm = { newName -> viewModel.renameMeeting(meeting.id, newName) },
            onDismiss = { renameTargetMeeting = null }
        )
    }
}

@Composable
private fun QuickActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        modifier = modifier
            .height(108.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.Start
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(contentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = contentColor,
                    modifier = Modifier.size(21.dp)
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.8f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun MeetingListCard(
    meeting: Meeting,
    isHost: Boolean,
    isAr: Boolean,
    onJoin: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit
) {
    val isActive = meeting.status == "ACTIVE"
    val isVideo = meeting.meetingType == MeetingType.VIDEO.raw
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = isActive, onClick = onJoin)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (isVideo) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.secondaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                    contentDescription = null,
                    tint = if (isVideo) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = meeting.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = meeting.meetingCode,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isActive) EmeraldLive.copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = if (isActive) (if (isAr) "ثابتة • ∞" else "Permanent • ∞")
                            else (if (isAr) "منتهية" else "Ended"),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isActive) EmeraldLive else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            if (isActive && isHost) {
                IconButton(onClick = onRename) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = if (isAr) "تغيير الاسم" else "Rename room",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (isActive) {
                IconButton(onClick = onShare) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = if (isAr) "مشاركة الرابط الثابت" else "Share permanent link",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
