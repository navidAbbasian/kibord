package com.navidabbasian.kibord.games.nofoozi.ui

import com.navidabbasian.kibord.core.ui.theme.isSkinnedStyle
import com.navidabbasian.kibord.core.ui.components.KiPill
import com.navidabbasian.kibord.core.ui.theme.kiShape
import com.navidabbasian.kibord.core.ui.theme.kiShapePercent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navidabbasian.kibord.core.audio.LocalSoundManager
import com.navidabbasian.kibord.core.ui.components.BobbingEmoji
import com.navidabbasian.kibord.core.ui.components.ConfettiOverlay
import com.navidabbasian.kibord.core.ui.components.GlassCard
import com.navidabbasian.kibord.core.ui.components.KButton
import com.navidabbasian.kibord.core.ui.components.ShareWinButton
import com.navidabbasian.kibord.core.ui.components.KButtonStyle
import com.navidabbasian.kibord.core.ui.components.StickerTitle
import com.navidabbasian.kibord.core.ui.components.TicketCard
import com.navidabbasian.kibord.core.ui.components.blobShape
import com.navidabbasian.kibord.core.ui.components.breathing
import com.navidabbasian.kibord.core.ui.theme.LocalGameAccent
import com.navidabbasian.kibord.core.ui.theme.kiExtras
import com.navidabbasian.kibord.core.ui.theme.teamColorFor
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.core.util.sameName
import com.navidabbasian.kibord.games.nofoozi.model.NfPlayer
import com.navidabbasian.kibord.games.nofoozi.viewmodel.NofooziUiState

/** تراشه‌ی قرصی انتخاب‌شدنی */
@Composable
private fun NfPillChip(text: String, selected: Boolean, onClick: () -> Unit) {
    if (isSkinnedStyle) { KiPill(text, selected, onClick); return }
    val accent = LocalGameAccent.current
    val extras = kiExtras
    val sound = LocalSoundManager.current
    Text(
        text = text,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .background(
                if (selected) Brush.verticalGradient(listOf(lerp(accent, Color.White, 0.12f), accent))
                else Brush.verticalGradient(listOf(extras.glassStrong, extras.glassStrong)),
                kiShapePercent(50)
            )
            .border(
                1.5.dp,
                if (selected) Color.White.copy(alpha = 0.5f) else extras.glassBorder,
                kiShapePercent(50)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                sound?.playButtonClick()
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 9.dp),
    )
}

/** تنظیم تعداد راند — جای «hostOptions» صفحه‌ی ورودِ مشترک؛ فقط میزبان استفاده می‌کند */
@Composable
fun NfRoundsOptions(rounds: Int, onRounds: (Int) -> Unit) {
    val accent = LocalGameAccent.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "🔁 تعداد راند",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            NfPillChip(text = "−", selected = false, onClick = { onRounds(rounds - 1) })
            Text(
                text = rounds.toPersianDigits(),
                fontSize = 30.sp,
                fontWeight = FontWeight.Black,
                color = accent,
            )
            NfPillChip(text = "+", selected = false, onClick = { onRounds(rounds + 1) })
        }
    }
}

/** پخش کلمه‌ها: هر کس کلمه‌ی خودش را می‌بیند و تایید می‌کند */
@Composable
fun NfRevealScreen(
    state: NofooziUiState,
    onSeen: () -> Unit,
) {
    val accent = LocalGameAccent.current
    val snapshot = state.snapshot
    val waitingCount = snapshot.connectedPlayers.count { !snapshot.hasSeen(it.name) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "راند ${snapshot.roundIndex.toPersianDigits()} از ${snapshot.totalRounds.toPersianDigits()}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(14.dp))

        TicketCard(modifier = Modifier.fillMaxWidth(), tilt = -1.5f) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "کلمه‌ی تو — فقط خودت ببین 🤫",
                    style = MaterialTheme.typography.labelMedium,
                    color = kiExtras.danger,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = state.myWord.ifBlank { "…" },
                    style = MaterialTheme.typography.displayMedium,
                    color = accent,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "شاید کلمه‌ی بقیه همین باشه، شاید هم تو نفوذی باشی و مال تو فرق کنه — هیچ‌کس نمی‌دونه!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        if (!state.iHaveSeen) {
            KButton(text = "دیدم، بریم! ✅", onClick = onSeen)
        } else {
            BobbingEmoji(emoji = "⏳", fontSize = 34.sp)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "منتظر ${waitingCount.toPersianDigits()} نفر دیگه…",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** بحث حضوری: هر کس یک توصیف می‌گوید؛ میزبان رای‌گیری را شروع می‌کند */
@Composable
fun NfDiscussionScreen(
    state: NofooziUiState,
    onStartVoting: () -> Unit,
) {
    val accent = LocalGameAccent.current
    val snapshot = state.snapshot

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        BobbingEmoji(emoji = "🗣", fontSize = 52.sp)
        Spacer(modifier = Modifier.height(10.dp))
        StickerTitle(text = "دور صحبت!", rotation = -2f, fontSize = 26.sp)
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "به نوبت، هر کس یک توصیف کوتاه از کلمه‌ش بگه — نه خیلی رو، نه خیلی دور!\nنفوذی باید جوری وانمود کنه که تابلو نشه",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(18.dp))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "کلمه‌ی تو:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = state.myWord.ifBlank { "…" },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    color = accent,
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        if (state.isHost) {
            KButton(text = "بریم رای‌گیری! 🗳", onClick = onStartVoting)
        } else {
            Text(
                text = "هر وقت بحث تموم شد، ${snapshot.hostName} رای‌گیری رو شروع می‌کنه",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** رای‌گیری: به نظرت نفوذی کیه؟ */
@Composable
fun NfVoteScreen(
    state: NofooziUiState,
    onVote: (String) -> Unit,
) {
    val snapshot = state.snapshot
    val waitingCount = snapshot.connectedPlayers.count { snapshot.voteOf(it.name) == null }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(26.dp))
        BobbingEmoji(emoji = "🗳", fontSize = 48.sp)
        Spacer(modifier = Modifier.height(8.dp))
        StickerTitle(text = "نفوذی کیه؟", rotation = 2f, fontSize = 26.sp)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (state.myVote == null) "به مشکوک‌ترین نفر رای بده!"
            else "رای دادی — تا بسته‌شدن رای‌گیری می‌تونی عوضش کنی",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            snapshot.players.filter { !sameName(it.name, state.myName) }.forEach { p ->
                val color = kiExtras.teamColors.teamColorFor(p.colorIndex)
                val selected = state.myVote?.let { sameName(it, p.name) } == true
                val sound = LocalSoundManager.current
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .background(
                            if (selected) color else kiExtras.glassStrong,
                            kiShape(22.dp)
                        )
                        .border(
                            2.dp,
                            if (selected) Color.White.copy(alpha = 0.7f) else kiExtras.glassBorder,
                            kiShape(22.dp)
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            sound?.playButtonClick()
                            onVote(p.name)
                        }
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                ) {
                    Text(text = if (selected) "🫵" else "🥸", fontSize = 22.sp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = p.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        Text(
            text = "منتظر رای ${waitingCount.toPersianDigits()} نفر…",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.navigationBarsPadding().height(16.dp))
    }
}

/** نتیجه‌ی راند: نفوذی رو شد! */
@Composable
fun NfRoundResultScreen(
    state: NofooziUiState,
    onProceed: () -> Unit,
) {
    val extras = kiExtras
    val snapshot = state.snapshot
    val undercovers = snapshot.undercoverNames
    val firstUndercover = snapshot.player(undercovers.firstOrNull() ?: "")
    val many = undercovers.size > 1

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(14.dp))
        Text(text = if (snapshot.caught) "🎉" else "😎", fontSize = 60.sp)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = when {
                snapshot.caught && many -> "یکی از نفوذی‌ها گرفتار شد!"
                snapshot.caught -> "نفوذی گرفتار شد!"
                many -> "نفوذی‌ها قِسِر در رفتن!"
                else -> "نفوذی قِسِر در رفت!"
            },
            style = MaterialTheme.typography.displayMedium,
            color = if (snapshot.caught) extras.success else extras.danger,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = (if (many) "نفوذی‌های این راند: " else "نفوذی این راند: ") +
                undercovers.joinToString("، ") +
                if (state.iWasUndercover) " (خودت! 🥸)" else "",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = kiExtras.teamColors.teamColorFor(firstUndercover?.colorIndex ?: 0),
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (snapshot.accusedName.isBlank()) "رای‌ها پخش شد و کسی اکثریت نیاورد!"
            else "بیشترین رای: ${snapshot.accusedName}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(14.dp))

        GlassCard(modifier = Modifier.fillMaxWidth(), strong = true) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text(
                    text = "کلمه‌ی جمع: ${
                        snapshot.players.firstOrNull { !snapshot.isUndercover(it.name) }
                            ?.let { snapshot.wordOf(it.name) } ?: "—"
                    }   •   کلمه‌ی نفوذی: ${snapshot.wordOf(undercovers.firstOrNull() ?: "")}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // راند آخر: مجموع‌ها تا «کی برد؟» مخفی می‌مانند تا هیجان بماند
        val suspense = snapshot.roundIndex >= snapshot.totalRounds
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                (if (suspense) snapshot.players else snapshot.players.sortedByDescending { it.totalScore })
                    .forEach { p ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = (if (snapshot.isUndercover(p.name)) "🥸 " else "") + p.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = kiExtras.teamColors.teamColorFor(p.colorIndex),
                            )
                            if (suspense) {
                                Box(modifier = Modifier.breathing(intensity = 0.06f, periodMs = 1400, phase = p.colorIndex * 1.1f)) {
                                    Text(
                                        text = "؟",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Black,
                                        color = kiExtras.gold,
                                    )
                                }
                            } else {
                                Text(
                                    text = p.totalScore.toPersianDigits(),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                if (suspense) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "🤫 مجموع‌ها مخفیه… بزن ببین کی برد!",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = kiExtras.gold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))
        if (state.isHost) {
            KButton(
                text = if (snapshot.roundIndex >= snapshot.totalRounds) "کی برد؟ 🏆" else "راند بعد!",
                onClick = onProceed,
            )
        } else {
            Text(
                text = "${snapshot.hostName} راند بعد رو شروع می‌کنه…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.navigationBarsPadding().height(16.dp))
    }
}

/** اعلام برنده */
@Composable
fun NfWinnerScreen(
    state: NofooziUiState,
    winners: List<NfPlayer>,
    onPlayAgain: () -> Unit,
    onExit: () -> Unit,
) {
    val snapshot = state.snapshot

    Box(modifier = Modifier.fillMaxSize()) {
        ConfettiOverlay()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(30.dp))
            Text(text = "🏆", fontSize = 80.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "کی برد؟",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = winners.joinToString(" و ") { it.name },
                style = MaterialTheme.typography.displayMedium,
                color = kiExtras.teamColors.teamColorFor(winners.firstOrNull()?.colorIndex ?: 0),
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(18.dp))

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    snapshot.players
                        .sortedByDescending { it.totalScore }
                        .forEachIndexed { rank, p ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (p in winners) "🥇" else (rank + 1).toPersianDigits(),
                                        fontSize = 17.sp,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = p.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = kiExtras.teamColors.teamColorFor(p.colorIndex),
                                    )
                                }
                                Text(
                                    text = p.totalScore.toPersianDigits(),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            ShareWinButton(
                gameId = "nofoozi",
                gameTitle = "کلمه‌ی نفوذی",
                gameEmoji = "🥸",
                winnerText = winners.joinToString(" و ") { it.name },
                scoreLines = snapshot.players.sortedByDescending { it.totalScore }
                    .map { it.name to it.totalScore.toPersianDigits() },
                winnerNames = winners.map { it.name },
            )
            Spacer(modifier = Modifier.height(10.dp))
            if (state.isHost) {
                KButton(text = "دوباره بازی کنیم!", onClick = onPlayAgain)
                Spacer(modifier = Modifier.height(10.dp))
            }
            KButton(text = "بازگشت به خانه", onClick = onExit, style = KButtonStyle.Glass)
        }
    }
}
