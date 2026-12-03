package com.navidabbasian.kibord.games.esmfamil.ui.screens

import com.navidabbasian.kibord.core.ui.components.kiPanel
import com.navidabbasian.kibord.core.ui.components.tileTextColor
import com.navidabbasian.kibord.core.ui.components.kiTile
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.navidabbasian.kibord.core.ui.components.BlobTextField
import com.navidabbasian.kibord.core.ui.components.BobbingEmoji
import com.navidabbasian.kibord.core.ui.components.GlassCard
import com.navidabbasian.kibord.core.ui.components.KButton
import com.navidabbasian.kibord.core.ui.components.StickerTitle
import com.navidabbasian.kibord.core.ui.components.blobShape
import com.navidabbasian.kibord.core.ui.components.breathing
import com.navidabbasian.kibord.core.ui.theme.LocalGameAccent
import com.navidabbasian.kibord.core.ui.theme.kiExtras
import com.navidabbasian.kibord.core.ui.theme.teamColorFor
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.games.esmfamil.logic.EfBotLevel
import com.navidabbasian.kibord.games.esmfamil.model.DEFAULT_TOPICS
import com.navidabbasian.kibord.games.esmfamil.model.EfPlayer
import com.navidabbasian.kibord.games.esmfamil.model.MAX_PLAYERS
import com.navidabbasian.kibord.games.esmfamil.model.MIN_PLAYERS
import com.navidabbasian.kibord.core.util.sameName
import com.navidabbasian.kibord.games.esmfamil.viewmodel.EsmFamilUiState
/** تراشه‌ی بازیکن: آواتار سنگریزه‌ای رنگی + اسم */
@Composable
fun EfPlayerChip(player: EfPlayer, isHost: Boolean, highlight: Boolean = false) {
    val color = kiExtras.teamColors.teamColorFor(player.colorIndex)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.graphicsLayer { alpha = if (player.connected) 1f else 0.4f }
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .then(if (highlight) Modifier.breathing(intensity = 0.05f, periodMs = 1600) else Modifier)
                .kiTile(
                    fill = color,
                    classicShape = blobShape(seed = player.name.hashCode()),
                    classicBrush = Brush.radialGradient(listOf(lerp(color, Color.White, 0.25f), color)),
                    classicBorder = if (highlight) Color.White.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.4f),
                    cornerDp = 16.dp, shadowOffset = 2.dp,
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = player.name.take(1),
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                color = tileTextColor(color),
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = if (isHost) "${player.name} 👑" else player.name,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
        )
    }
}

/** لابی: جمعِ بازیکن‌ها + تنظیمات میزبان */
@Composable
fun EfLobbyScreen(
    state: EsmFamilUiState,
    onToggleTopic: (String) -> Unit,
    onAddTopic: (String) -> Unit,
    onRoundSeconds: (Int) -> Unit,
    onTotalRounds: (Int) -> Unit,
    onStopEnabled: (Boolean) -> Unit,
    onBotLevel: (EfBotLevel) -> Unit,
    onStart: () -> Unit,
) {
    val accent = LocalGameAccent.current
    val extras = kiExtras
    val sound = LocalSoundManager.current
    val snapshot = state.snapshot
    var customTopic by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(18.dp))
        StickerTitle(text = "لابی بازی", rotation = -2f, fontSize = 26.sp)
        Spacer(modifier = Modifier.height(14.dp))

        // ---- بازیکن‌ها ----
        GlassCard(modifier = Modifier.fillMaxWidth(), strong = true) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                Text(
                    text = "بازیکن‌ها (${snapshot.players.size.toPersianDigits()} از ${MAX_PLAYERS.toPersianDigits()})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                snapshot.players.chunked(4).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally)
                    ) {
                        row.forEach { p ->
                            EfPlayerChip(player = p, isHost = sameName(p.name, snapshot.hostName))
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (state.isHost) {
            if (state.botMode) {
                // ---- سطح ربات ----
                SettingLabel("🤖 سطح ربات")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    EfBotLevel.entries.forEach { level ->
                        EfPillChip(
                            text = level.title,
                            selected = state.botLevel == level,
                            onClick = { sound?.playButtonClick(); onBotLevel(level) },
                        )
                    }
                }
                Text(
                    text = "ربات موضوع‌های دلخواهِ خودت رو بلد نیست — اون‌ها رو خالی می‌ذاره!",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                )
                Spacer(modifier = Modifier.height(14.dp))
            }

            // ---- مدت راند ----
            SettingLabel("⏱ مدت هر راند")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(60, 90, 120).forEach { s ->
                    EfPillChip(
                        text = "${s.toPersianDigits()} ثانیه",
                        selected = snapshot.settings.roundSeconds == s,
                        onClick = { sound?.playButtonClick(); onRoundSeconds(s) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))

            // ---- حالت استپ ----
            SettingLabel("✋ استپ")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EfPillChip(
                    text = "استپ داره ✋",
                    selected = snapshot.settings.stopEnabled,
                    onClick = { sound?.playButtonClick(); onStopEnabled(true) },
                )
                EfPillChip(
                    text = "بدون استپ ⏱",
                    selected = !snapshot.settings.stopEnabled,
                    onClick = { sound?.playButtonClick(); onStopEnabled(false) },
                )
            }
            Text(
                text = if (snapshot.settings.stopEnabled)
                    "هر کی همه رو پر کرد می‌تونه استپ بزنه و راند رو ببنده"
                else "استپ نداریم — همه تا آخرِ زمان می‌نویسن",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            )
            Spacer(modifier = Modifier.height(14.dp))

            // ---- تعداد راند ----
            SettingLabel("🔁 تعداد راند")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                EfPillChip(text = "−", selected = false, onClick = {
                    sound?.playButtonClick(); onTotalRounds(snapshot.settings.totalRounds - 1)
                })
                Text(
                    text = snapshot.settings.totalRounds.toPersianDigits(),
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    color = accent,
                )
                EfPillChip(text = "+", selected = false, onClick = {
                    sound?.playButtonClick(); onTotalRounds(snapshot.settings.totalRounds + 1)
                })
            }
            Spacer(modifier = Modifier.height(14.dp))

            // ---- موضوعات ----
            SettingLabel("🗂 موضوعات این بازی (${snapshot.settings.topics.size.toPersianDigits()} تا)")
            val allTopics = (DEFAULT_TOPICS + snapshot.settings.topics).distinct()
            allTopics.chunked(3).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    row.forEach { topic ->
                        EfPillChip(
                            text = topic,
                            selected = topic in snapshot.settings.topics,
                            onClick = { sound?.playButtonClick(); onToggleTopic(topic) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f)) {
                    BlobTextField(
                        value = customTopic,
                        onValueChange = { customTopic = it },
                        placeholder = "موضوع دلخواه…",
                        tilt = -0.6f,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                EfPillChip(text = "➕ اضافه", selected = customTopic.isNotBlank(), onClick = {
                    sound?.playButtonClick()
                    onAddTopic(customTopic)
                    customTopic = ""
                })
            }

            Spacer(modifier = Modifier.height(12.dp))
            if (state.roomCode.isNotBlank()) {
                // ---- بازی اینترنتی: کد اتاق را بلند و خوانا نشان بده ----
                Text(
                    text = "این کد رو به رفقات بگو:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = state.roomCode,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 6.sp,
                    color = LocalGameAccent.current,
                    modifier = Modifier
                        .kiPanel(kiShape(14.dp), strong = true, classicBorder = false)
                        .border(1.5.dp, LocalGameAccent.current.copy(alpha = 0.6f), kiShape(14.dp))
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
            } else if (state.hostAddress.isNotBlank()) {
                Text(
                    text = "اتصال دستی مهمان‌ها: ${state.hostAddress}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            val canStart = snapshot.players.count { it.connected } >= MIN_PLAYERS &&
                snapshot.settings.topics.size >= 2
            KButton(
                text = when {
                    snapshot.players.count { it.connected } < MIN_PLAYERS -> "منتظر حداقل ${MIN_PLAYERS.toPersianDigits()} بازیکن…"
                    snapshot.settings.topics.size < 2 -> "حداقل ۲ موضوع انتخاب کن"
                    else -> "شروع بازی!"
                },
                enabled = canStart,
                onClick = onStart,
            )
        } else {
            Spacer(modifier = Modifier.height(10.dp))
            BobbingEmoji(emoji = "🍿", fontSize = 40.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "منتظریم ${snapshot.hostName} بازی رو شروع کنه…",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "موضوعات: ${snapshot.settings.topics.joinToString("، ")}\n" +
                    "هر راند ${snapshot.settings.roundSeconds.toPersianDigits()} ثانیه — " +
                    "${snapshot.settings.totalRounds.toPersianDigits()} راند\n" +
                    if (snapshot.settings.stopEnabled) "با استپ ✋" else "بدون استپ ⏱",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(modifier = Modifier.navigationBarsPadding().height(16.dp))
    }
}

@Composable
private fun SettingLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        textAlign = TextAlign.Right,
    )
}

/** تراشه‌ی قرصی انتخاب‌شدنی — زبان مشترک تنظیمات لابی */
@Composable
fun EfPillChip(text: String, selected: Boolean, onClick: () -> Unit) {
    if (isSkinnedStyle) { KiPill(text, selected, onClick); return }
    val accent = LocalGameAccent.current
    val extras = kiExtras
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
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 9.dp),
    )
}
