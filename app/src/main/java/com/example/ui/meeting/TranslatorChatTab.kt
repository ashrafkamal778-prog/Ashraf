package com.example.ui.meeting

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MeetingMessage
import com.example.data.MessageSourceType
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.RoseEndCall
import com.example.ui.theme.TealGlow
import com.example.ui.theme.TealSecondary
import com.example.util.SupportedLanguages

@Composable
fun TranslatorChatTab(
    messages: List<MeetingMessage>,
    translatedMessages: Map<String, String>,
    liveTurns: List<LiveTranslationTurn>,
    currentUserId: String,
    myLanguage: String,
    partnerLanguage: String,
    isContinuousListening: Boolean,
    isTranslating: Boolean,
    partialSpeechText: String,
    isAr: Boolean,
    onPickMyLanguage: () -> Unit,
    onPickPartnerLanguage: () -> Unit,
    onSwapLanguages: () -> Unit,
    onToggleContinuousTranslator: () -> Unit,
    onSpeakText: (String, String) -> Unit,
    onSendMessage: (String, MessageSourceType) -> Unit,
    onDictateChat: () -> Unit,
    onRequestMessageTranslation: (MeetingMessage) -> Unit,
    modifier: Modifier = Modifier
) {
    var chatInput by remember { mutableStateOf("") }
    val myLang = SupportedLanguages.byCode(myLanguage)
    val partnerLang = SupportedLanguages.byCode(partnerLanguage)

    LaunchedEffect(messages, myLanguage) {
        messages.forEach { msg ->
            if (!SupportedLanguages.isSameBaseLanguage(msg.sourceLanguage, myLanguage)) {
                onRequestMessageTranslation(msg)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Live Continuous Voice Translator Hero Card
        Card(
            shape = RoundedCornerShape(24.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(IndigoDeep, IndigoPrimary, TealSecondary)
                        )
                    )
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isAr) "الترجمة الصوتية الفورية" else "Live Voice Translator",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isAr) "تحدث بحرية وسيُترجم صوتك تلقائياً دون ضغط أزرار"
                                else "Hands-free continuous translation with natural voice",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        if (isTranslating) {
                            CircularProgressIndicator(
                                color = TealGlow,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Language Switch Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LangPill(
                            flag = myLang.flag,
                            label = myLang.nativeName,
                            modifier = Modifier
                                .weight(1f)
                                .clickable(onClick = onPickMyLanguage)
                                .testTag("translator_source_lang")
                        )
                        IconButton(
                            onClick = onSwapLanguages,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = if (isAr) "تبديل اللغتين" else "Swap languages",
                                tint = Color.White
                            )
                        }
                        LangPill(
                            flag = partnerLang.flag,
                            label = partnerLang.nativeName,
                            modifier = Modifier
                                .weight(1f)
                                .clickable(onClick = onPickPartnerLanguage)
                                .testTag("translator_target_lang")
                        )
                    }

                    // Continuous Listen Action Bar
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isContinuousListening) RoseEndCall else Color.White,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onToggleContinuousTranslator)
                            .testTag("toggle_live_translator_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isContinuousListening) Icons.Rounded.Stop else Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = if (isContinuousListening) Color.White else IndigoDeep
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isContinuousListening) {
                                    if (isAr) "إيقاف الترجمة التلقائية" else "Stop Live Translation"
                                } else {
                                    if (isAr) "ابدأ الترجمة الصوتية المستمرة" else "Start Hands-Free Translation"
                                },
                                color = if (isContinuousListening) Color.White else IndigoDeep,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    if (partialSpeechText.isNotBlank()) {
                        Text(
                            text = "“$partialSpeechText”",
                            style = MaterialTheme.typography.bodySmall,
                            color = TealGlow
                        )
                    }

                    // Latest translated spoken turn preview
                    liveTurns.firstOrNull()?.let { latest ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Black.copy(alpha = 0.28f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = latest.originalText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.78f)
                                    )
                                    Text(
                                        text = latest.translatedText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                IconButton(
                                    onClick = { onSpeakText(latest.translatedText, latest.targetLang) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VolumeUp,
                                        contentDescription = if (isAr) "تشغيل الصوت المترجم" else "Play audio",
                                        tint = TealGlow
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Chat & Live Transcript Stream
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isAr) "ابدأ المحادثة أو فعّل الترجمة الصوتية لتظهر النصوص المترجمة هنا."
                            else "Start chatting or enable voice translation to see live transcripts here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(messages, key = { it.id }) { msg ->
                    val isMine = msg.senderId == currentUserId
                    val translated = translatedMessages[msg.id]
                        ?: msg.translatedText?.takeIf { it.isNotBlank() }
                    val srcLang = SupportedLanguages.byCode(msg.sourceLanguage)
                    val isVoice = msg.sourceType == MessageSourceType.VOICE.raw

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (isMine) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.padding(
                                start = if (isMine) 44.dp else 0.dp,
                                end = if (isMine) 0.dp else 44.dp
                            )
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${srcLang.flag} ${msg.senderName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (isVoice) {
                                        Spacer(Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.Mic,
                                            contentDescription = "Voice",
                                            tint = TealSecondary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = msg.originalText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (!translated.isNullOrBlank() && translated != msg.originalText) {
                                    Spacer(Modifier.height(4.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = translated,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TealSecondary,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                onSpeakText(
                                                    translated,
                                                    msg.targetLanguage ?: myLanguage
                                                )
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.VolumeUp,
                                                contentDescription = "Speak",
                                                tint = TealSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Chat Input Bar with Speech-to-Text Mic
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onDictateChat,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .testTag("chat_mic_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = if (isAr) "إملاء صوتي" else "Voice to text",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            OutlinedTextField(
                value = chatInput,
                onValueChange = { if (it.length <= 2000) chatInput = it },
                placeholder = { Text(if (isAr) "اكتب رسالة وستُترجم تلقائياً..." else "Type a message (auto-translated)...") },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_input_field")
            )
            IconButton(
                onClick = {
                    val trimmed = chatInput.trim()
                    if (trimmed.isNotEmpty()) {
                        onSendMessage(trimmed, MessageSourceType.CHAT)
                        chatInput = ""
                    }
                },
                enabled = chatInput.isNotBlank(),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (chatInput.isNotBlank()) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .testTag("chat_send_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = if (isAr) "إرسال" else "Send",
                    tint = if (chatInput.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun LangPill(
    flag: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.16f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(text = flag, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.width(6.dp))
            Text(
                text = label.substringBefore(" ("),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                maxLines = 1
            )
        }
    }
}
