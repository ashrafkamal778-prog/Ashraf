package com.example.ui.meeting

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.FrontHand
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.StopScreenShare
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Meeting
import com.example.data.Participant
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AmberBright
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.RoseEndCall
import com.example.ui.theme.TealGlow
import com.example.util.SupportedLanguages

@Composable
fun CallStageTab(
    meeting: Meeting?,
    participants: List<Participant>,
    currentUserId: String,
    cameraEnabled: Boolean,
    micEnabled: Boolean,
    handRaised: Boolean,
    liveCaption: String?,
    isAr: Boolean,
    onToggleCamera: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleHand: () -> Unit,
    onToggleScreenShare: () -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val screenShareActive = meeting?.screenShareActive == true

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp
        val gridColumns = when {
            participants.size <= 1 -> 1
            isWide && participants.size >= 3 -> 3
            else -> 2
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Screen sharing banner
            if (screenShareActive) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = IndigoPrimary.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ScreenShare,
                            contentDescription = null,
                            tint = IndigoPrimary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (isAr)
                                "${meeting?.screenSharerName ?: "مشارك"} يشارك الشاشة الآن"
                            else
                                "${meeting?.screenSharerName ?: "A participant"} is sharing screen",
                            style = MaterialTheme.typography.labelLarge,
                            color = IndigoPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Participant Video/Audio Grid
            Box(modifier = Modifier.weight(1f)) {
                if (participants.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isAr) "جارٍ الاتصال بالغرفة..." else "Joining room...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(gridColumns),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(participants, key = { it.userId }) { participant ->
                            ParticipantTile(
                                participant = participant,
                                isMe = participant.userId == currentUserId,
                                isAr = isAr,
                                singleTile = participants.size == 1,
                                landscape = isWide
                            )
                        }
                    }
                }

            // Floating Live Subtitle Caption Overlay
            if (!liveCaption.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xDD0F172A),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp, start = 8.dp, end = 8.dp)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = TealGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = liveCaption,
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Bottom Call Controls Dock
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF0F172A),
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CallControlButton(
                    icon = if (micEnabled) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                    contentDescription = if (isAr) "الميكروفون" else "Microphone",
                    active = micEnabled,
                    activeColor = Color(0xFF1E293B),
                    inactiveColor = RoseEndCall,
                    testTag = "toggle_mic_button",
                    onClick = onToggleMic
                )
                CallControlButton(
                    icon = if (cameraEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                    contentDescription = if (isAr) "الكاميرا" else "Camera",
                    active = cameraEnabled,
                    activeColor = Color(0xFF1E293B),
                    inactiveColor = RoseEndCall,
                    testTag = "toggle_camera_button",
                    onClick = onToggleCamera
                )
                CallControlButton(
                    icon = if (screenShareActive) Icons.Rounded.StopScreenShare else Icons.Rounded.ScreenShare,
                    contentDescription = if (isAr) "مشاركة الشاشة" else "Share screen",
                    active = screenShareActive,
                    activeColor = IndigoPrimary,
                    inactiveColor = Color(0xFF1E293B),
                    testTag = "toggle_screenshare_button",
                    onClick = onToggleScreenShare
                )
                CallControlButton(
                    icon = Icons.Rounded.FrontHand,
                    contentDescription = if (isAr) "رفع اليد" else "Raise hand",
                    active = handRaised,
                    activeColor = AmberBright,
                    inactiveColor = Color(0xFF1E293B),
                    testTag = "toggle_hand_button",
                    onClick = onToggleHand
                )
                CallControlButton(
                    icon = Icons.Rounded.CallEnd,
                    contentDescription = if (isAr) "مغادرة" else "Leave",
                    active = true,
                    activeColor = RoseEndCall,
                    inactiveColor = RoseEndCall,
                    testTag = "leave_meeting_button",
                    onClick = onLeave
                )
            }
        }
    }
    }
}

@Composable
private fun ParticipantTile(
    participant: Participant,
    isMe: Boolean,
    isAr: Boolean,
    singleTile: Boolean,
    landscape: Boolean = false
) {
    val borderColor by animateColorAsState(
        targetValue = if (participant.speaking) EmeraldLive else Color.Transparent,
        label = "speakingBorder"
    )
    val lang = SupportedLanguages.byCode(participant.languageCode)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFF131A2F),
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(
                when {
                    landscape && singleTile -> 1.85f
                    landscape -> 1.35f
                    singleTile -> 0.92f
                    else -> 0.85f
                }
            )
            .border(width = 3.dp, color = borderColor, shape = RoundedCornerShape(24.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = if (participant.cameraEnabled) {
                            listOf(Color(0xFF312E81), Color(0xFF0F172A))
                        } else {
                            listOf(Color(0xFF1E293B), Color(0xFF0F172A))
                        }
                    )
                )
        ) {
            // Top badges: language + hand raised
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.45f)
                ) {
                    Text(
                        text = "${lang.flag} ${lang.code.substringBefore("-").uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                if (participant.handRaised) {
                    Surface(
                        shape = CircleShape,
                        color = AmberBright
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FrontHand,
                            contentDescription = "Hand raised",
                            tint = Color.White,
                            modifier = Modifier
                                .padding(5.dp)
                                .size(14.dp)
                        )
                    }
                }
            }

            // Center avatar
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                UserAvatar(
                    name = participant.displayName,
                    photoUrl = participant.photoUrl,
                    size = if (singleTile) 96.dp else 64.dp
                )
                Spacer(Modifier.height(8.dp))
                if (participant.speaking) {
                    Text(
                        text = if (isAr) "يتحدث الآن..." else "Speaking...",
                        style = MaterialTheme.typography.labelSmall,
                        color = TealGlow
                    )
                }
            }

            // Bottom name & mic status bar
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xCC000000))
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isMe) "${participant.displayName} (${if (isAr) "أنت" else "You"})" else participant.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Start
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(if (participant.micEnabled) EmeraldLive.copy(alpha = 0.85f) else RoseEndCall),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (participant.micEnabled) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CallControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val bg = if (active) activeColor else inactiveColor
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(50.dp)
            .clip(CircleShape)
            .background(bg)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
    }
}
