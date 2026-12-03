package com.navidabbasian.kibord.games.proverb

import com.navidabbasian.kibord.core.ui.theme.isSkinnedStyle
import com.navidabbasian.kibord.core.ui.components.KiPill
import com.navidabbasian.kibord.core.ui.theme.kiOffset
import com.navidabbasian.kibord.core.ui.theme.kiShapePercent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navidabbasian.kibord.core.audio.LocalSoundManager
import com.navidabbasian.kibord.core.ui.components.BlobTextField
import com.navidabbasian.kibord.core.ui.components.BobbingEmoji
import com.navidabbasian.kibord.core.ui.components.ConfettiOverlay
import com.navidabbasian.kibord.core.ui.components.GlassCard
import com.navidabbasian.kibord.core.ui.components.KButton
import com.navidabbasian.kibord.core.ui.components.KButtonStyle
import com.navidabbasian.kibord.core.ui.components.ShareWinButton
import com.navidabbasian.kibord.core.ui.components.StickerTitle
import com.navidabbasian.kibord.core.ui.components.TeamMedallions
import com.navidabbasian.kibord.core.ui.components.TicketCard
import com.navidabbasian.kibord.core.ui.components.breathing
import com.navidabbasian.kibord.core.ui.theme.LocalGameAccent
import com.navidabbasian.kibord.core.ui.theme.kiExtras
import com.navidabbasian.kibord.core.ui.theme.teamColorFor
import com.navidabbasian.kibord.core.util.toPersianDigits

// ================= صفحه‌ها =================

@Composable
internal fun PvTeamNamesScreen(
    state: PvUiState,
    onNameChanged: (Int, String) -> Unit,
    onConfirm: () -> Unit,
) {
    val teamColors = kiExtras.teamColors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(26.dp))
        BobbingEmoji(emoji = "📜", fontSize = 54.sp)
        Spacer(modifier = Modifier.height(10.dp))
        StickerTitle(text = "ضرب‌المثل نصفه", rotation = -2f)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "گوینده نصف اول مثل رو می‌خونه — تیمش باید ادامه‌ش رو کامل کنه!",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(22.dp))

        repeat(2) { i ->
            BlobTextField(
                value = state.teamNames.getOrElse(i) { "" },
                onValueChange = { onNameChanged(i, it.take(20)) },
                placeholder = "تیم ${(i + 1).toPersianDigits()}",
                color = teamColors.teamColorFor(i),
                badge = (i + 1).toPersianDigits(),
                tilt = if (i % 2 == 0) -1.2f else 1.2f,
                phase = i * 1.6f,
                modifier = Modifier
                    .padding(vertical = 7.dp)
                    .kiOffset(x = if (i % 2 == 0) (-6).dp else 6.dp)
            )
        }

        Spacer(modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(vertical = 12.dp)
        ) {
            KButton(text = "ادامه", onClick = onConfirm)
        }
    }
}

/** تراشه‌ی قرصی انتخاب‌شدنی تنظیمات */
@Composable
internal fun PvPill(text: String, selected: Boolean, onClick: () -> Unit) {
    if (isSkinnedStyle) { KiPill(text, selected, onClick); return }
    val accent = LocalGameAccent.current
    val extras = kiExtras
    val sound = LocalSoundManager.current
    val interaction = remember { MutableInteractionSource() }
    Text(
        text = text,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .background(if (selected) accent else extras.glassStrong, kiShapePercent(50))
            .clickable(interactionSource = interaction, indication = null) {
                sound?.playButtonClick()
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 9.dp),
    )
}

@Composable
internal fun PvSettingsScreen(
    state: PvUiState,
    onSeconds: (Int) -> Unit,
    onRounds: (Int) -> Unit,
    onStart: () -> Unit,
) {
    val accent = LocalGameAccent.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(30.dp))
        BobbingEmoji(emoji = "⏱", fontSize = 48.sp)
        Spacer(modifier = Modifier.height(10.dp))
        StickerTitle(text = "تنظیمات بازی", rotation = 2f, fontSize = 26.sp)
        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "مدت هر نوبت",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(45, 60, 90).forEach { sec ->
                PvPill(
                    text = "${sec.toPersianDigits()} ثانیه",
                    selected = state.turnSeconds == sec,
                    onClick = { onSeconds(sec) },
                )
            }
        }
        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "تعداد راند (هر راند یک نوبت برای هر تیم)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            PvPill(text = "−", selected = false, onClick = { onRounds(state.totalRounds - 1) })
            Text(
                text = state.totalRounds.toPersianDigits(),
                fontSize = 32.sp,
                fontWeight = FontWeight.Black,
                color = accent,
            )
            PvPill(text = "+", selected = false, onClick = { onRounds(state.totalRounds + 1) })
        }

        Spacer(modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(vertical = 12.dp)
        ) {
            KButton(text = "شروع بازی!", onClick = onStart)
        }
    }
}

@Composable
internal fun PvTurnReadyScreen(
    state: PvUiState,
    team: Int,
    onStart: () -> Unit,
) {
    val color = kiExtras.teamColors.teamColorFor(team)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        TeamMedallions(
            count = 2,
            nameOf = state::teamDisplayName,
            scoreOf = { state.scores[it] },
            highlight = team,
        )
        Spacer(modifier = Modifier.height(26.dp))
        Text(
            text = "راند ${state.roundIndex.toPersianDigits()} از ${state.totalRounds.toPersianDigits()}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))
        BobbingEmoji(emoji = "📜", fontSize = 52.sp)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "نوبت ${state.teamDisplayName(team)}",
            style = MaterialTheme.typography.displayMedium,
            color = color,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "گوشی دست گوینده — نصف اول مثل رو بخون،\nتیمت باید ادامه‌ش رو درست کامل کنه!",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(28.dp))
        KButton(text = "آماده‌ام — شروع!", onClick = onStart, accent = color)
    }
}

@Composable
internal fun PvTurnScreen(
    state: PvUiState,
    onCorrect: () -> Unit,
    onMissed: () -> Unit,
) {
    val extras = kiExtras
    val accent = LocalGameAccent.current
    val urgent = state.secondsLeft <= 5

    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val progress by animateFloatAsState(
        targetValue = if (state.turnSeconds == 0) 0f else state.secondsLeft.toFloat() / state.turnSeconds,
        animationSpec = tween(300),
        label = "proverb_progress"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .size(84.dp)
                .then(if (urgent) Modifier.breathing(intensity = 0.06f, periodMs = 600) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(84.dp)) {
                drawArc(
                    color = extras.glassStrong,
                    startAngle = -90f, sweepAngle = 360f, useCenter = false,
                    style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = if (urgent) extras.danger else extras.gold,
                    startAngle = -90f, sweepAngle = 360f * progress, useCenter = false,
                    style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            Text(
                text = state.secondsLeft.toPersianDigits(),
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                color = if (urgent) extras.danger else MaterialTheme.colorScheme.onBackground,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "✅ ${state.turnCorrect.toPersianDigits()}   ❌ ${state.turnMissed.toPersianDigits()}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))

        // ---- کارت مثل ----
        val card = state.currentCard
        TicketCard(modifier = Modifier.fillMaxWidth(), tilt = -1.2f) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "بلند بخون 📢",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "«${card?.start ?: "—"}…»",
                    style = MaterialTheme.typography.displayMedium,
                    fontSize = 30.sp,
                    color = accent,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "جواب — فقط خودت ببین 🤫",
                    style = MaterialTheme.typography.labelMedium,
                    color = extras.danger,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = card?.end ?: "—",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // ---- دکمه‌ها ----
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
        ) {
            KButton(text = "کامل کرد! ✅", onClick = onCorrect, accent = extras.success)
            Spacer(modifier = Modifier.height(8.dp))
            KButton(text = "بلد نبودن ❌", onClick = onMissed, style = KButtonStyle.Glass)
        }
    }
}

@Composable
internal fun PvTurnEndScreen(
    state: PvUiState,
    team: Int,
    correct: Int,
    missed: Int,
    onProceed: () -> Unit,
) {
    val color = kiExtras.teamColors.teamColorFor(team)
    val extras = kiExtras
    // نوبت آخرِ راند آخر: مجموع‌ها تا لحظه‌ی «کی برد؟» مخفی می‌مانند
    val suspense = state.roundIndex >= state.totalRounds && team == 1

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        BobbingEmoji(emoji = "⏰", fontSize = 52.sp)
        Spacer(modifier = Modifier.height(10.dp))
        StickerTitle(text = "وقت تموم شد!", rotation = -2f, fontSize = 26.sp)
        Spacer(modifier = Modifier.height(18.dp))

        GlassCard(modifier = Modifier.fillMaxWidth(), strong = true) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = state.teamDisplayName(team),
                    style = MaterialTheme.typography.titleLarge,
                    color = color,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "✅ ${correct.toPersianDigits()} کامل    ❌ ${missed.toPersianDigits()} جاموند",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "امتیاز این نوبت: ${correct.toPersianDigits()}",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    color = extras.success,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        if (suspense) {
            Box(modifier = Modifier.breathing(intensity = 0.04f, periodMs = 1300)) {
                Text(
                    text = "🤫 مجموع امتیازها مخفیه… بزن ببین کی برد!",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = extras.gold,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            TeamMedallions(
                count = 2,
                nameOf = state::teamDisplayName,
                scoreOf = { state.scores[it] },
            )
        }
        Spacer(modifier = Modifier.height(26.dp))
        KButton(
            text = if (suspense) "کی برد؟ 🏆" else "ادامه",
            onClick = onProceed,
            modifier = Modifier.navigationBarsPadding(),
        )
    }
}

@Composable
internal fun PvWinnerScreen(
    state: PvUiState,
    winners: List<Int>,
    onPlayAgain: () -> Unit,
    onExitToHub: () -> Unit,
) {
    val teamColors = kiExtras.teamColors

    Box(modifier = Modifier.fillMaxSize()) {
        ConfettiOverlay()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(text = "🏆", fontSize = 80.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "کی برد؟",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = if (winners.size > 1) "مساوی! ${winners.joinToString(" و ") { state.teamDisplayName(it) }}"
                else state.teamDisplayName(winners.firstOrNull() ?: 0),
                style = MaterialTheme.typography.displayMedium,
                color = teamColors.teamColorFor(winners.firstOrNull() ?: 0),
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(20.dp))
            TeamMedallions(
                count = 2,
                nameOf = state::teamDisplayName,
                scoreOf = { state.scores[it] },
            )
            Spacer(modifier = Modifier.height(28.dp))
            ShareWinButton(
                gameId = "proverb",
                gameTitle = "ضرب‌المثل نصفه",
                gameEmoji = "📜",
                winnerText = if (winners.size > 1) "مساوی!" else state.teamDisplayName(winners.firstOrNull() ?: 0),
                scoreLines = (0 until 2).map { state.teamDisplayName(it) to state.scores[it].toPersianDigits() },
                winnerNames = winners.map { state.teamDisplayName(it) },
            )
            Spacer(modifier = Modifier.height(10.dp))
            KButton(text = "دوباره بازی کنیم!", onClick = onPlayAgain)
            Spacer(modifier = Modifier.height(10.dp))
            KButton(text = "بازگشت به خانه", onClick = onExitToHub, style = KButtonStyle.Glass)
        }
    }
}

