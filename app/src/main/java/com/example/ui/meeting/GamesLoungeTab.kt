package com.example.ui.meeting

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Help
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GameSession
import com.example.data.GameType
import com.example.data.Participant
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberBright
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.RoseEndCall
import com.example.ui.theme.TealSecondary

@Composable
fun GamesLoungeTab(
    games: List<GameSession>,
    participants: List<Participant>,
    currentUserId: String,
    isGenerating: Boolean,
    isAr: Boolean,
    onLaunchGame: (GameType) -> Unit,
    onSubmitAnswer: (GameSession, Int, (Boolean) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeGame = games.firstOrNull()
    var showHint by remember(activeGame?.id) { mutableStateOf(false) }
    var lastAnswerResult by remember(activeGame?.id) { mutableStateOf<Boolean?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        contentPadding = PaddingValues(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Games Hero Banner
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(144.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_miroo_games_banner),
                        contentDescription = if (isAr) "ألعاب ميروو الجماعية" else "Miroo party games",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xD9312E81), Color(0x554338CA))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isAr) "ساحة الألعاب الجماعية" else "Multiplayer Games Lounge",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isAr) "العب وتنافس مع الجميع مباشرة أثناء المكالمة!"
                            else "Play & compete live with everyone in the call!",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }

        // Game Mode Launchers (2x2 Grid)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GameModeCard(
                        icon = Icons.Rounded.Help,
                        title = if (isAr) "أسئلة وأجوبة" else "Trivia Quiz",
                        color = IndigoPrimary,
                        enabled = !isGenerating,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("launch_trivia_button"),
                        onClick = { onLaunchGame(GameType.TRIVIA) }
                    )
                    GameModeCard(
                        icon = Icons.Rounded.Psychology,
                        title = if (isAr) "ألغاز وذكاء" else "Brain Riddles",
                        color = TealSecondary,
                        enabled = !isGenerating,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("launch_riddle_button"),
                        onClick = { onLaunchGame(GameType.RIDDLE) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GameModeCard(
                        icon = Icons.Rounded.Extension,
                        title = if (isAr) "تخمين الكلمة" else "Guess Word",
                        color = AmberAccent,
                        enabled = !isGenerating,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("launch_guess_button"),
                        onClick = { onLaunchGame(GameType.GUESS_WORD) }
                    )
                    GameModeCard(
                        icon = Icons.Rounded.Bolt,
                        title = if (isAr) "تحدي السرعة" else "Speed Challenge",
                        color = Color(0xFF7C3AED),
                        enabled = !isGenerating,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("launch_challenge_button"),
                        onClick = { onLaunchGame(GameType.CHALLENGE) }
                    )
                }
            }
        }

        if (isGenerating) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = if (isAr) "جارٍ تجهيز جولة جديدة..." else "Preparing a fresh game round...",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Active / Latest Game Card
        activeGame?.let { game ->
            item(key = game.id) {
                val alreadyAnswered = currentUserId in game.answeredBy
                val isFinished = game.status == "FINISHED"
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isFinished) EmeraldLive.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = if (isFinished) {
                                        if (isAr) "فائز: ${game.winnerName ?: "بطل"}" else "Winner: ${game.winnerName ?: "Champ"}"
                                    } else {
                                        if (isAr) "الجولة #${game.roundNumber}" else "Round #${game.roundNumber}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isFinished) EmeraldLive else MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                            if (!game.hintText.isNullOrBlank()) {
                                TextButton(onClick = { showHint = !showHint }) {
                                    Icon(
                                        Icons.Rounded.Lightbulb,
                                        contentDescription = null,
                                        tint = AmberBright,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isAr) "تلميح" else "Hint")
                                }
                            }
                        }

                        Text(
                            text = game.questionText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        if (showHint && !game.hintText.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = game.hintText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        game.options.forEachIndexed { idx, option ->
                            val isCorrect = idx == game.correctIndex.toInt()
                            val bgColor = when {
                                isFinished && isCorrect -> EmeraldLive.copy(alpha = 0.18f)
                                lastAnswerResult == false && alreadyAnswered && !isCorrect ->
                                    MaterialTheme.colorScheme.surfaceVariant
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = bgColor,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isFinished && !alreadyAnswered) {
                                        onSubmitAnswer(game, idx) { ok ->
                                            lastAnswerResult = ok
                                        }
                                    }
                                    .testTag("game_option_$idx")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isFinished && isCorrect) EmeraldLive
                                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = ('A' + idx).toString(),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isFinished && isCorrect) Color.White
                                            else MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = option,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        if (lastAnswerResult == true) {
                            Text(
                                text = if (isAr) "إجابة صحيحة! +10 نقاط" else "Correct! +10 points",
                                color = EmeraldLive,
                                fontWeight = FontWeight.Bold
                            )
                        } else if (lastAnswerResult == false && alreadyAnswered) {
                            Text(
                                text = if (isAr) "حاول في الجولة القادمة!" else "Better luck next round!",
                                color = RoseEndCall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (isFinished) {
                            Button(
                                onClick = { onLaunchGame(GameType.fromRaw(game.gameType)) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (isAr) "جولة جديدة" else "Next Round")
                            }
                        }
                    }
                }
            }
        }

        // Live Leaderboard
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = AmberBright)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isAr) "ترتيب المتنافسين" else "Leaderboard",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        itemsIndexed(participants.sortedByDescending { it.score }, key = { _, p -> p.userId }) { rank, player ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "#${rank + 1}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (rank == 0) AmberAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(34.dp)
                    )
                    UserAvatar(name = player.displayName, photoUrl = player.photoUrl, size = 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = player.displayName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Text(
                            text = "${player.score} ${if (isAr) "نقطة" else "pts"}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GameModeCard(
    icon: ImageVector,
    title: String,
    color: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = color.copy(alpha = 0.12f),
        modifier = modifier
            .height(64.dp)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(color),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
