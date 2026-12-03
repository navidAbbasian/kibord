package com.navidabbasian.kibord.games.forehead

import com.navidabbasian.kibord.core.ui.components.kiPanel
import com.navidabbasian.kibord.core.ui.theme.isSkinnedStyle
import com.navidabbasian.kibord.core.ui.components.KiPill
import com.navidabbasian.kibord.core.ui.theme.kiOffset
import com.navidabbasian.kibord.core.ui.theme.kiShapePercent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navidabbasian.kibord.core.audio.LocalSoundManager
import com.navidabbasian.kibord.core.ui.components.BlobTextField
import com.navidabbasian.kibord.core.ui.components.BobbingEmoji
import com.navidabbasian.kibord.core.ui.components.ChoiceBubble
import com.navidabbasian.kibord.core.ui.components.ConfettiOverlay
import com.navidabbasian.kibord.core.ui.components.GlassCard
import com.navidabbasian.kibord.core.ui.components.KButton
import com.navidabbasian.kibord.core.ui.components.KButtonStyle
import com.navidabbasian.kibord.core.ui.components.ShareWinButton
import com.navidabbasian.kibord.core.ui.components.StickerTitle
import com.navidabbasian.kibord.core.ui.components.TeamMedallions
import com.navidabbasian.kibord.core.ui.components.blobShape
import com.navidabbasian.kibord.core.ui.components.breathing
import com.navidabbasian.kibord.core.ui.theme.LocalGameAccent
import com.navidabbasian.kibord.core.ui.theme.kiExtras
import com.navidabbasian.kibord.core.ui.theme.teamColorFor
import com.navidabbasian.kibord.core.util.toPersianDigits

/** انتخاب دو یا سه تیم — حباب‌های آشنای اپ */
@Composable
internal fun FhTeamCountScreen(onSelected: (Int) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(26.dp))
        BobbingEmoji(emoji = "🤳", fontSize = 54.sp)
        Spacer(modifier = Modifier.height(10.dp))
        StickerTitle(text = "حدس روی پیشونی", rotation = -2f)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "تیمی بازی کنید! هر نوبت یکی گوشی رو می‌ذاره رو پیشونیش — چند تیم هستید؟",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(30.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally)
        ) {
            listOf(2, 3).forEachIndexed { i, count ->
                ChoiceBubble(
                    main = count.toPersianDigits(),
                    sub = "تیم",
                    size = 132.dp,
                    mainFontSize = 36.sp,
                    accent = kiExtras.teamColors.teamColorFor(i),
                    tilt = if (i == 0) -3f else 3f,
                    phase = i * 1.5f,
                    modifier = if (i == 1) Modifier.kiOffset(y = 18.dp) else Modifier,
                    onClick = { onSelected(count) }
                )
            }
        }
    }
}

/** ورود نام تیم‌ها + تعداد راند */
@Composable
internal fun FhTeamNamesScreen(
    state: FhUiState,
    onRounds: (Int) -> Unit,
    onNameChanged: (Int, String) -> Unit,
    onConfirm: () -> Unit,
) {
    val accent = LocalGameAccent.current
    val extras = kiExtras
    val sound = LocalSoundManager.current
    val teamColors = kiExtras.teamColors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(24.dp))
        BobbingEmoji(emoji = "🤳", fontSize = 50.sp)
        Spacer(modifier = Modifier.height(8.dp))
        StickerTitle(text = "اسم تیم‌ها", rotation = -2f, fontSize = 26.sp)
        Spacer(modifier = Modifier.height(14.dp))

        repeat(state.teamCount) { i ->
            BlobTextField(
                value = state.teamNames.getOrElse(i) { "" },
                onValueChange = { onNameChanged(i, it.take(20)) },
                placeholder = "تیم ${(i + 1).toPersianDigits()}",
                color = teamColors.teamColorFor(i),
                badge = (i + 1).toPersianDigits(),
                tilt = if (i % 2 == 0) -1.2f else 1.2f,
                phase = i * 1.6f,
                modifier = Modifier.padding(vertical = 6.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "🔁 تعداد راند (هر راند یک نوبت برای هر تیم)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            FhPill(text = "−", selected = false, onClick = { onRounds(state.totalRounds - 1) })
            Text(
                text = state.totalRounds.toPersianDigits(),
                fontSize = 30.sp,
                fontWeight = FontWeight.Black,
                color = accent,
            )
            FhPill(text = "+", selected = false, onClick = { onRounds(state.totalRounds + 1) })
        }

        Spacer(modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(vertical = 12.dp)
        ) {
            KButton(text = "بریم بازی!", onClick = onConfirm)
        }
    }
}

/** تراشه‌ی قرصی کوچک */
@Composable
internal fun FhPill(text: String, selected: Boolean, onClick: () -> Unit) {
    if (isSkinnedStyle) { KiPill(text, selected, onClick); return }
    val accent = LocalGameAccent.current
    val extras = kiExtras
    val sound = LocalSoundManager.current
    val interaction = remember { MutableInteractionSource() }
    Text(
        text = text,
        fontSize = 15.sp,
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
internal fun FhCategoryScreen(state: FhUiState, onSelect: (String) -> Unit) {
    val extras = kiExtras
    val sound = LocalSoundManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(20.dp))
        BobbingEmoji(emoji = "🤳", fontSize = 50.sp)
        Spacer(modifier = Modifier.height(8.dp))
        StickerTitle(text = "حدس روی پیشونی", rotation = -2f, fontSize = 26.sp)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "نوبت ${state.teamDisplayName(state.currentTeam)} — یه دسته انتخاب کنید:",
            style = MaterialTheme.typography.bodyMedium,
            color = kiExtras.teamColors.teamColorFor(state.currentTeam),
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(14.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(count = state.categories.size, key = { state.categories[it].first }) { i ->
                val (name, emoji) = state.categories[i]
                val interaction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .kiPanel(blobShape(seed = i), strong = true, classicBorder = false)
                        .clickable(interactionSource = interaction, indication = null) {
                            sound?.playButtonClick()
                            onSelect(name)
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = emoji, fontSize = 24.sp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
internal fun FhReadyScreen(
    state: FhUiState,
    onSeconds: (Int) -> Unit,
    onStart: () -> Unit,
) {
    val accent = LocalGameAccent.current
    val extras = kiExtras
    val sound = LocalSoundManager.current
    val playerColor = kiExtras.teamColors.teamColorFor(state.currentTeam)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (state.roundIndex >= state.totalRounds) {
            Box(modifier = Modifier.breathing(intensity = 0.04f, periodMs = 1300)) {
                Text(
                    text = "🤫 راند آخره — مجموع‌ها مخفیه!",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = extras.gold,
                )
            }
        } else {
            TeamMedallions(
                count = state.teamCount,
                nameOf = state::teamDisplayName,
                scoreOf = { state.totalScores[it] },
                highlight = state.currentTeam,
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "راند ${state.roundIndex.toPersianDigits()} از ${state.totalRounds.toPersianDigits()}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        BobbingEmoji(emoji = "🤳", fontSize = 52.sp)
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "نوبت ${state.teamDisplayName(state.currentTeam)}",
            style = MaterialTheme.typography.displayMedium,
            fontSize = 30.sp,
            color = playerColor,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "دسته: ${state.selectedCategory}",
            style = MaterialTheme.typography.titleLarge,
            color = accent,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "یکی از تیم گوشی رو می‌ذاره رو پیشونیش — گوشی خودش افقی می‌شه.\n" +
                "خم به جلو = درست ✅   خم به عقب = رد ⏭\n(لمس نیمه‌های صفحه هم کار می‌کنه)",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = 24.sp,
        )
        Spacer(modifier = Modifier.height(20.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(60, 90).forEach { sec ->
                val selected = state.turnSeconds == sec
                val interaction = remember { MutableInteractionSource() }
                Text(
                    text = "${sec.toPersianDigits()} ثانیه",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .background(if (selected) accent else extras.glassStrong, kiShapePercent(50))
                        .clickable(interactionSource = interaction, indication = null) {
                            sound?.playButtonClick()
                            onSeconds(sec)
                        }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        KButton(text = "بذار رو پیشونی و شروع کن!", onClick = onStart, accent = playerColor)
    }
}

@Composable
internal fun FhPlayScreen(
    state: FhUiState,
    onCorrect: () -> Unit,
    onPass: () -> Unit,
) {
    val extras = kiExtras
    val accent = LocalGameAccent.current
    val urgent = state.secondsLeft <= 5

    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // ---- نیمه‌ی بالا: رد (خم به عقب) ----
        val passInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.5f)
                .background(Brush.verticalGradient(listOf(extras.warning.copy(alpha = 0.25f), Color.Transparent)))
                .clickable(interactionSource = passInteraction, indication = null, onClick = onPass),
            contentAlignment = Alignment.TopCenter
        ) {
            Row(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "⏭ رد — خم به عقب",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = state.secondsLeft.toPersianDigits(),
                    fontSize = if (urgent) 44.sp else 34.sp,
                    fontWeight = FontWeight.Black,
                    color = if (urgent) extras.danger else MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        // ---- کلمه‌ی بزرگ وسط ----
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(modifier = Modifier.breathing(intensity = 0.03f, periodMs = 1800)) {
                Text(
                    text = state.currentWord,
                    fontSize = 56.sp,
                    fontWeight = FontWeight.Black,
                    color = accent,
                    textAlign = TextAlign.Center,
                    lineHeight = 68.sp,
                )
            }
        }

        // ---- نیمه‌ی پایین: درست (خم به جلو) ----
        val okInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.5f)
                .background(Brush.verticalGradient(listOf(Color.Transparent, extras.success.copy(alpha = 0.30f))))
                .clickable(interactionSource = okInteraction, indication = null, onClick = onCorrect),
            contentAlignment = Alignment.BottomCenter
        ) {
            Row(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "✅ ${state.correctWords.size.toPersianDigits()}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = extras.success,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "درست — خم به جلو",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun FhResultScreen(
    state: FhUiState,
    onAdjust: (Int) -> Unit,
    onNextPlayer: () -> Unit,
    onCategories: () -> Unit,
) {
    val extras = kiExtras
    val sound = LocalSoundManager.current
    val playerColor = kiExtras.teamColors.teamColorFor(state.currentTeam)

    Box(modifier = Modifier.fillMaxSize()) {
        if (state.correctWords.size >= 5) ConfettiOverlay()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(10.dp))
            BobbingEmoji(emoji = "🎯", fontSize = 44.sp)
            Spacer(modifier = Modifier.height(6.dp))
            StickerTitle(text = "نوبت ${state.teamDisplayName(state.currentTeam)}", rotation = -2f, fontSize = 24.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "✅ ${state.correctWords.size.toPersianDigits()} درست    ⏭ ${state.passedWords.size.toPersianDigits()} رد",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(10.dp))

            // ---- بررسی امتیاز: جمع می‌تواند حکم نهایی را کم و زیاد کند ----
            GlassCard(modifier = Modifier.fillMaxWidth(), strong = true) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "بررسی امتیاز این نوبت",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        val minus = remember { MutableInteractionSource() }
                        Text(
                            text = "−۱",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .kiPanel(kiShapePercent(50), strong = true, classicBorder = false)
                                .clickable(interactionSource = minus, indication = null) {
                                    sound?.playButtonClick(); onAdjust(-1)
                                }
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                        )
                        Text(
                            text = state.turnScore.toPersianDigits(),
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.Black,
                            color = if (state.turnScore >= 0) extras.success else extras.danger,
                        )
                        val plus = remember { MutableInteractionSource() }
                        Text(
                            text = "+۱",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .kiPanel(kiShapePercent(50), strong = true, classicBorder = false)
                                .clickable(interactionSource = plus, indication = null) {
                                    sound?.playButtonClick(); onAdjust(1)
                                }
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                        )
                    }
                    if (state.turnBonus != 0) {
                        Text(
                            text = "حکم داورها: ${if (state.turnBonus > 0) "+" else "−"}${kotlin.math.abs(state.turnBonus).toPersianDigits()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = extras.gold,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            GlassCard(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
                LazyColumn(modifier = Modifier.padding(14.dp)) {
                    items(count = state.correctWords.size) { i ->
                        Text(
                            text = "✅ ${state.correctWords[i]}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = extras.success,
                            modifier = Modifier.padding(vertical = 2.dp),
                        )
                    }
                    items(count = state.passedWords.size) { i ->
                        Text(
                            text = "⏭ ${state.passedWords[i]}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 2.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            KButton(
                text = if (state.currentTeam == state.teamCount - 1 && state.roundIndex >= state.totalRounds)
                    "ثبت — کی برد؟ 🏆" else "ثبت — تیم بعد",
                onClick = onNextPlayer,
                accent = playerColor,
            )
            Spacer(modifier = Modifier.height(8.dp))
            KButton(
                text = "ثبت و دسته‌ی دیگه",
                onClick = onCategories,
                style = KButtonStyle.Glass,
                modifier = Modifier.navigationBarsPadding(),
            )
        }
    }
}

@Composable
internal fun FhWinnerScreen(
    state: FhUiState,
    winners: List<Int>,
    onPlayAgain: () -> Unit,
    onExitToHub: () -> Unit,
) {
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
            Text(text = "🏆", fontSize = 76.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "کی برد؟",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = winners.joinToString(" و ") { state.teamDisplayName(it) },
                style = MaterialTheme.typography.displayMedium,
                color = kiExtras.teamColors.teamColorFor(winners.firstOrNull() ?: 0),
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(18.dp))

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    (0 until state.teamCount)
                        .sortedByDescending { state.totalScores[it] }
                        .forEachIndexed { rank, i ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (i in winners) "🥇" else (rank + 1).toPersianDigits(),
                                        fontSize = 17.sp,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = state.teamDisplayName(i),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = kiExtras.teamColors.teamColorFor(i),
                                    )
                                }
                                Text(
                                    text = state.totalScores[i].toPersianDigits(),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            ShareWinButton(
                gameId = "forehead",
                gameTitle = "حدس روی پیشونی",
                gameEmoji = "🤳",
                winnerText = winners.joinToString(" و ") { state.teamDisplayName(it) },
                scoreLines = (0 until state.teamCount).map { state.teamDisplayName(it) to state.totalScores[it].toPersianDigits() },
                winnerNames = winners.map { state.teamDisplayName(it) },
            )
            Spacer(modifier = Modifier.height(10.dp))
            KButton(text = "دوباره بازی کنیم!", onClick = onPlayAgain)
            Spacer(modifier = Modifier.height(10.dp))
            KButton(text = "بازگشت به خانه", onClick = onExitToHub, style = KButtonStyle.Glass)
        }
    }
}

