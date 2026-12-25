package com.navidabbasian.kibord.games.whoami

import com.navidabbasian.kibord.core.ui.components.kiPanel
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navidabbasian.kibord.core.ui.components.BlobTextField
import com.navidabbasian.kibord.core.ui.components.BobbingEmoji
import com.navidabbasian.kibord.core.ui.components.ConfettiOverlay
import com.navidabbasian.kibord.core.ui.components.GlassCard
import com.navidabbasian.kibord.core.ui.components.KButton
import com.navidabbasian.kibord.core.ui.components.KButtonStyle
import com.navidabbasian.kibord.core.ui.components.ShareWinButton
import com.navidabbasian.kibord.core.ui.components.StickerTitle
import com.navidabbasian.kibord.core.ui.components.blobShape
import com.navidabbasian.kibord.core.ui.components.breathing
import com.navidabbasian.kibord.core.ui.theme.LocalGameAccent
import com.navidabbasian.kibord.core.ui.theme.kiExtras
import com.navidabbasian.kibord.core.ui.theme.teamColorFor
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.games.whoami.model.WaPlayer
import com.navidabbasian.kibord.games.whoami.model.WaSnapshot


@Composable
internal fun WaWriteScreen(
    state: WhoAmIUiState,
    onDraftChanged: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val snapshot = state.snapshot
    val pendingTarget = state.myPendingTargets.firstOrNull()
    val waitingCount = snapshot.connectedPlayers.count {
        snapshot.pendingTargetsOf(it.name).isNotEmpty()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "راند ${snapshot.roundIndex.toPersianDigits()} از ${snapshot.totalRounds.toPersianDigits()}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))
        BobbingEmoji(emoji = "🤫", fontSize = 48.sp)
        Spacer(modifier = Modifier.height(8.dp))

        when {
            // پشتیبان: اگر به هر دلیلی هدفی برای من قرعه نخورده باشد
            state.myTargets.isEmpty() -> {
                Text(
                    text = "این راند تو نمی‌نویسی — قرعه‌ی نوشتن به بقیه افتاد!",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "نگران نباش، برای تو هم دارن کلمه می‌نویسن 😏 منتظر ${waitingCount.toPersianDigits()} نویسنده…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            pendingTarget != null -> {
                Text(
                    text = "یواشکی برای $pendingTarget یه کلمه بنویس!",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = kiExtras.teamColors.teamColorFor(snapshot.player(pendingTarget)?.colorIndex ?: 0),
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "آدم معروف، شخصیت کارتونی یا حتی یکی از همین جمع — فقط خودش نفهمه!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(18.dp))
                BlobTextField(
                    value = state.myDraft,
                    onValueChange = onDraftChanged,
                    placeholder = "مثلاً: فردوسی، باب اسفنجی…",
                    badge = "🏷️",
                    tilt = -1f,
                )
                val suggestions = com.navidabbasian.kibord.core.content.simpleBankWords(com.navidabbasian.kibord.protocol.Bank.WHO)
                androidx.compose.material3.TextButton(onClick={
                    suggestions.filterNot { it==state.myDraft }.randomOrNull()?.let(onDraftChanged)
                }) { Text("پیشنهاد از بانک محتوا") }
                Spacer(modifier = Modifier.height(16.dp))
                KButton(
                    text = "فرستادم 🤐",
                    enabled = state.myDraft.isNotBlank(),
                    onClick = onSubmit,
                )
            }

            else -> {
                BobbingEmoji(emoji = "⏳", fontSize = 36.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "کلمه‌هات رسید! منتظر ${waitingCount.toPersianDigits()} نویسنده‌ی دیگه…",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** شمارش معکوس ۵ ثانیه‌ای با صدا — گوشی‌ها می‌روند روی پیشانی */
@Composable
internal fun WaCountdownScreen(state: WhoAmIUiState) {
    val accent = LocalGameAccent.current

    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "📱 گوشی رو بذار رو پیشونیت — صفحه رو به جمع!",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "بعد از شمارش، کلمه‌ت ظاهر می‌شه؛ با تکون دادن سر به جلو سوال بپرس!",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(14.dp))
        Box(modifier = Modifier.breathing(intensity = 0.08f, periodMs = 1000)) {
            Text(
                text = state.countdownLeft.toPersianDigits(),
                fontSize = 96.sp,
                fontWeight = FontWeight.Black,
                color = accent,
            )
        }
    }
}

@Composable
internal fun WaPlayScreen(
    state: WhoAmIUiState,
    onGuessed: () -> Unit,
) {
    val accent = LocalGameAccent.current
    val extras = kiExtras
    val snapshot = state.snapshot
    val stillPlaying = snapshot.connectedPlayers.filter { snapshot.stillPlaying(it.name) }

    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    when {
        // ---- روی پیشانی: کلمه + شمارنده‌ی سوال، افقی ----
        state.iAmStillPlaying -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.statusBarsPadding().height(6.dp))
                Text(
                    text = "نخونش! 🙈 راند ${snapshot.roundIndex.toPersianDigits()} — هر تکون سر به جلو = یه سوال",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = extras.danger,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // ---- کلمه‌ی روی پیشانی — بقیه می‌خوانند ----
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .breathing(intensity = 0.03f, periodMs = 1800),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = state.myForeheadName.ifBlank { "…" },
                            fontSize = 56.sp,
                            fontWeight = FontWeight.Black,
                            color = accent,
                            textAlign = TextAlign.Center,
                            lineHeight = 68.sp,
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    // ---- عدد سوال‌های باقی‌مانده کنار کلمه ----
                    Column(
                        modifier = Modifier
                            .kiPanel(blobShape(seed = 3), strong = true, classicBorder = false)
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = state.myQuestionsLeft.toPersianDigits(),
                            fontSize = 44.sp,
                            fontWeight = FontWeight.Black,
                            color = if (state.myQuestionsLeft <= 3) extras.danger else extras.success,
                        )
                        Text(
                            text = "سوال مونده",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "فهمیدی کی هستی؟ گوشی رو بردار و دکمه رو بزن!",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                KButton(
                    text = "جواب دادم! ✅",
                    onClick = onGuessed,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = 10.dp),
                )
            }
        }

        // ---- جواب دادم: توی لیست راند بعد ----
        state.iHaveGuessed -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(24.dp))
                BobbingEmoji(emoji = "😎", fontSize = 52.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "آفرین! تو «${state.myForeheadName}» بودی",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = extras.success,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "با ${state.myQuestionsUsed.toPersianDigits()} سوال جواب دادی — +${state.myQuestionsLeft.coerceAtLeast(1).toPersianDigits()} امتیاز! رفتی لیست راند بعد 🏁",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                WaWaitingList(snapshot = snapshot, stillPlaying = stillPlaying)
            }
        }

        // ---- سوال‌ها تمام شد: باخت این راند ----
        state.iAmOut -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(24.dp))
                BobbingEmoji(emoji = "😵", fontSize = 52.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "سوال‌هات تموم شد — این راند رو باختی!",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = extras.danger,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "تو «${state.myForeheadName}» بودی! غصه نخور، راند بعد جبران کن 💪",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                WaWaitingList(snapshot = snapshot, stillPlaying = stillPlaying)
            }
        }

        // ---- کلمه‌ای برای من نرسید (نویسنده‌ام قطع شد) ----
        else -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                BobbingEmoji(emoji = "🫥", fontSize = 48.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "این راند کلمه‌ای بهت نرسید — راند بعد حتماً بازی می‌کنی!",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** لیست کسانی که جواب دادند و کسانی که هنوز روی پیشانی‌اند */
@Composable
internal fun WaWaitingList(snapshot: WaSnapshot, stillPlaying: List<WaPlayer>) {
    Spacer(modifier = Modifier.height(14.dp))
    if (snapshot.guessedOrder.isNotEmpty()) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = "🏁 لیست راند بعد (به ترتیب جواب):",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = snapshot.guessedOrder.joinToString("  ←  "),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
    Text(
        text = "هنوز رو پیشونی: ${stillPlaying.joinToString("، ") { it.name }.ifBlank { "—" }}",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 8.dp),
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = "به بقیه کمک بده — فقط لو نده! 🤐",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun WaRoundResultScreen(
    state: WhoAmIUiState,
    onNextRound: () -> Unit,
) {
    val extras = kiExtras
    val snapshot = state.snapshot
    val isLastRound = snapshot.roundIndex >= snapshot.totalRounds
    // مرتب بر اساس سوال کمتر؛ بازنده‌ها ته لیست
    val played = snapshot.players
        .filter { snapshot.assignmentOf(it.name).isNotBlank() }
        .sortedWith(
            compareBy(
                { snapshot.isOut(it.name) },
                { snapshot.questionsUsedOf(it.name) },
            )
        )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        BobbingEmoji(emoji = "🎉", fontSize = 48.sp)
        Spacer(modifier = Modifier.height(6.dp))
        StickerTitle(
            text = "راند ${snapshot.roundIndex.toPersianDigits()} از ${snapshot.totalRounds.toPersianDigits()} تموم شد!",
            rotation = -2f,
            fontSize = 24.sp,
        )
        Spacer(modifier = Modifier.height(14.dp))

        // ---- رو شدن کلمه‌ها و امتیاز راند ----
        GlassCard(modifier = Modifier.fillMaxWidth(), strong = true) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "🏷️ کی، کی بود؟ (سوال کمتر = امتیاز بیشتر)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                played.forEach { p ->
                    val out = snapshot.isOut(p.name)
                    val used = snapshot.questionsUsedOf(p.name)
                    val gained = snapshot.questionsLeftOf(p.name).coerceAtLeast(1)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${p.name} ← ${snapshot.assignmentOf(p.name)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = kiExtras.teamColors.teamColorFor(p.colorIndex),
                            )
                            Text(
                                text = if (out) "سوال‌هاش تموم شد 😵" else "با ${used.toPersianDigits()} سوال جواب داد",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = if (out) "باخت!" else "+${gained.toPersianDigits()}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = if (out) extras.danger else extras.success,
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        // ---- جدول امتیازهای کل ----
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "💯 مجموع امتیازها",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                snapshot.players.sortedByDescending { it.totalScore }.forEach { p ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = p.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = kiExtras.teamColors.teamColorFor(p.colorIndex),
                        )
                        Text(
                            text = p.totalScore.toPersianDigits(),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        if (state.isHost) {
            KButton(
                text = if (isLastRound) "کی برد؟ 🏆" else "راند بعد! 🔁",
                onClick = onNextRound,
                modifier = Modifier.navigationBarsPadding(),
            )
        } else {
            Text(
                text = if (isLastRound) "الان ${snapshot.hostName} برنده رو اعلام می‌کنه…"
                else "منتظریم ${snapshot.hostName} راند بعد رو شروع کنه…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.navigationBarsPadding(),
            )
        }
    }
}

@Composable
internal fun WaGameOverScreen(
    state: WhoAmIUiState,
    winners: List<WaPlayer>,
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
                    snapshot.players.sortedByDescending { it.totalScore }.forEachIndexed { rank, p ->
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

            Spacer(modifier = Modifier.height(20.dp))
            ShareWinButton(
                gameId = "who_am_i",
                gameTitle = "من کی‌ام؟",
                gameEmoji = "🏷️",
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
