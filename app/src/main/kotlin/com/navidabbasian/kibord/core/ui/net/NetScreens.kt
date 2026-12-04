package com.navidabbasian.kibord.core.ui.net

import com.navidabbasian.kibord.core.ui.components.kiPanel
import com.navidabbasian.kibord.core.ui.theme.kiOffset
import com.navidabbasian.kibord.core.ui.theme.kiShape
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navidabbasian.kibord.core.net.NetUiState
import com.navidabbasian.kibord.core.net.lan.LanDiscoveredGame
import com.navidabbasian.kibord.core.ui.components.BlobTextField
import com.navidabbasian.kibord.core.ui.components.BobbingEmoji
import com.navidabbasian.kibord.core.ui.components.ChoiceBubble
import com.navidabbasian.kibord.core.ui.components.GlassCard
import com.navidabbasian.kibord.core.ui.components.KButton
import com.navidabbasian.kibord.core.ui.components.KButtonStyle
import com.navidabbasian.kibord.core.ui.components.StickerTitle
import com.navidabbasian.kibord.core.ui.components.TicketCard
import com.navidabbasian.kibord.core.ui.components.breathing
import com.navidabbasian.kibord.core.ui.theme.LocalGameAccent
import com.navidabbasian.kibord.core.ui.theme.kiExtras
import com.navidabbasian.kibord.core.util.toPersianDigits

/**
 * صفحه‌های مشترکِ بازیِ چندگوشی — همان چیزی که تخته‌نرد دارد، برای همه‌ی
 * بازی‌ها: ورود (اسم + میزبان/بپیوند)، پیوستن (کشف خودکار
 * یا آدرس دستی)، لابی (صندلی‌ها) و پرده‌های قطعی. هر بازی فقط ایموجی و
 * تیتر و لیست صندلی‌های خودش را می‌دهد.
 */

/** یک صندلی در لابی */
data class LobbySeat(
    val name: String,
    val kind: LobbySeatKind,
    /** برای مهمان‌ها: وصل است؟ */
    val connected: Boolean = true,
    /** برچسب کوچک کنار اسم — مثلاً تیم یا رنگ مهره */
    val tag: String? = null,
)

enum class LobbySeatKind { HOST, GUEST, BOT, EMPTY }

/** انتخاب راه بازی: با ربات روی همین گوشی، یا با دوستان روی چند گوشی */
@Composable
fun NetModeBubbles(
    localMain: String,
    localSub: String,
    localEmoji: String,
    onLocal: () -> Unit,
    onNetwork: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(26.dp, Alignment.CenterHorizontally),
    ) {
        ChoiceBubble(
            main = localMain,
            sub = localSub,
            emoji = localEmoji,
            size = 148.dp,
            mainFontSize = 22.sp,
            tilt = -3f,
            onClick = onLocal,
        )
        ChoiceBubble(
            main = "چند گوشی",
            sub = "وای‌فای یا هات‌اسپات\nبا دوستان",
            emoji = "📶",
            size = 148.dp,
            mainFontSize = 22.sp,
            tilt = 3f,
            phase = 1.5f,
            modifier = Modifier.kiOffset(y = 26.dp),
            onClick = onNetwork,
        )
    }
}

/** کارت پهنِ «چند گوشی» زیر گزینه‌های محلیِ صفحه‌ی تنظیمات هر بازی */
@Composable
fun NetModeCard(onClick: () -> Unit, modifier: Modifier = Modifier, sub: String = "با دوستات روی وای‌فای یا هات‌اسپات — هر کس با گوشی خودش") {
    GlassCard(modifier = modifier.fillMaxWidth(), cornerRadius = 22.dp, strong = true, onClick = onClick, tilt = -0.6f) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = "📶", fontSize = 26.sp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "چند گوشی",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** ورود شبکه‌ای: اسم خودت را بگو، بعد میزبان شو یا بپیوند */
@Composable
fun NetEntryScreen(
    net: NetUiState,
    emoji: String,
    title: String,
    onNameChanged: (String) -> Unit,
    onHost: () -> Unit,
    onJoin: () -> Unit,
    subtitle: String = "هر کدوم با گوشی خودتون — یکی میزبان می‌شه و بقیه بهش می‌پیوندن",
    /** تنظیمات خاص بازی (تعداد بازیکن، هدف…) که فقط میزبان انتخاب می‌کند */
    hostOptions: (@Composable () -> Unit)? = null,
) {
    var showNameError by remember { mutableStateOf(false) }
    val guardName: (() -> Unit) -> Unit = { action ->
        if (net.myName.isBlank()) showNameError = true else action()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(30.dp))
        BobbingEmoji(emoji = emoji, fontSize = 58.sp)
        Spacer(modifier = Modifier.height(10.dp))
        StickerTitle(text = title, rotation = -2f, fontSize = 26.sp)
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(24.dp))

        BlobTextField(
            value = net.myName,
            onValueChange = {
                onNameChanged(it)
                if (it.isNotBlank()) showNameError = false
            },
            placeholder = "اسمت چیه؟ (شناسه‌ی تو در بازی)",
            badge = "👤",
            tilt = -1f,
        )

        hostOptions?.let {
            Spacer(modifier = Modifier.height(20.dp))
            it()
        }
        Spacer(modifier = Modifier.height(30.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(26.dp, Alignment.CenterHorizontally),
        ) {
            ChoiceBubble(
                main = "میزبان شو",
                sub = "میز رو بچین و\nدوستات رو دعوت کن",
                emoji = "👑",
                size = 148.dp,
                mainFontSize = 22.sp,
                tilt = -3f,
                onClick = { guardName(onHost) },
            )
            ChoiceBubble(
                main = "بپیوند",
                sub = "به میزِ ساخته‌شده\nوصل شو",
                emoji = "🚪",
                size = 148.dp,
                mainFontSize = 22.sp,
                tilt = 3f,
                phase = 1.5f,
                modifier = Modifier.kiOffset(y = 26.dp),
                onClick = { guardName(onJoin) },
            )
        }

        if (showNameError && net.myName.isBlank()) {
            Spacer(modifier = Modifier.height(40.dp))
            Box(modifier = Modifier.breathing(intensity = 0.04f, periodMs = 1100)) {
                StickerTitle(text = "✋ اول اسمت رو بنویس!", accent = kiExtras.danger, rotation = -2f, fontSize = 22.sp)
            }
        }
        net.connectError?.let {
            Spacer(modifier = Modifier.height(14.dp))
            Text(text = it, style = MaterialTheme.typography.labelLarge, color = kiExtras.danger, textAlign = TextAlign.Center)
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

/** پیوستن: بازی‌های پیداشده در شبکه + اتصال دستی */
@Composable
fun NetJoinScreen(
    net: NetUiState,
    emoji: String,
    onJoin: (LanDiscoveredGame) -> Unit,
    onManualJoin: (String) -> Unit,
    hostLabel: (hostName: String) -> String = { "میزِ $it" },
) {
    var manualAddress by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(24.dp))
        BobbingEmoji(emoji = "📡", fontSize = 46.sp)
        Spacer(modifier = Modifier.height(8.dp))
        StickerTitle(text = "به کدوم میز بپیوندیم؟", rotation = 2f, fontSize = 24.sp)
        Spacer(modifier = Modifier.height(16.dp))

        if (net.discovered.isEmpty()) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(modifier = Modifier.breathing(intensity = 0.05f, periodMs = 1800)) {
                        Text(text = "🔎", fontSize = 30.sp)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "دنبال بازی می‌گردم…\nمیزبان باید بازی رو ساخته باشه و همه روی یک وای‌فای یا هات‌اسپات باشید",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(count = net.discovered.size, key = { net.discovered[it].hostName }) { i ->
                    val game = net.discovered[i]
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp,
                        strong = true,
                        tilt = if (i % 2 == 0) -1f else 1f,
                        onClick = { onJoin(game) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(text = emoji, fontSize = 26.sp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = hostLabel(game.hostName),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "لمس کن تا وصل شی",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(text = "🚪", fontSize = 20.sp)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "پیدا نشد؟ آدرسِ نمایش‌داده‌شده در لابی میزبان رو بزن:",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        BlobTextField(
            value = manualAddress,
            onValueChange = { manualAddress = it },
            placeholder = "مثلاً 192.168.1.5",
            badge = "🔗",
            tilt = 0.8f,
        )
        Spacer(modifier = Modifier.height(10.dp))
        KButton(
            text = if (net.connecting) "در حال اتصال…" else "اتصال دستی",
            enabled = !net.connecting && manualAddress.isNotBlank(),
            onClick = { onManualJoin(manualAddress.trim()) },
        )
        net.connectError?.let {
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = it, style = MaterialTheme.typography.labelLarge, color = kiExtras.danger, textAlign = TextAlign.Center)
        }
        Spacer(modifier = Modifier.navigationBarsPadding().height(12.dp))
    }
}

/**
 * لابی: صندلی‌ها، کد اتاق یا آدرس، و دکمه‌ی شروع برای میزبان.
 * صندلی‌های خالی موقع شروع با ربات پر می‌شوند — لابی همین را می‌گوید.
 */
@Composable
fun NetLobbyScreen(
    net: NetUiState,
    emoji: String,
    title: String,
    seats: List<LobbySeat>,
    isHost: Boolean,
    canStart: Boolean,
    onStart: () -> Unit,
    /** توضیح زیر لیست — مثلاً «حداقل یک دوست لازمه» */
    hint: String? = null,
    /** تنظیمات میزبان که مهمان‌ها هم باید ببینند (مثلاً «تا ۵ برد») */
    summary: String? = null,
    /** بازی دو نفره: با پیوستن حریف خودکار شروع می‌شود، دکمه‌ی شروع ندارد */
    autoStart: Boolean = false,
    /** میزبان روی یک صندلی بزند (مثلاً ربات/خالی کردنش) */
    onSeatTap: ((Int) -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(32.dp))
        BobbingEmoji(emoji = emoji, fontSize = 52.sp)
        Spacer(modifier = Modifier.height(12.dp))
        StickerTitle(text = "لابی $title", rotation = -2f, fontSize = 24.sp)
        summary?.let {
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.height(18.dp))

        if (net.hostAddress.isNotBlank()) {
            Text(
                text = "اتصال دستی دوستات: ${net.hostAddress}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        GlassCard(modifier = Modifier.fillMaxWidth(), strong = true) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                seats.forEachIndexed { i, seat ->
                    LobbySeatRow(index = i, seat = seat, onTap = onSeatTap?.takeIf { isHost && seat.kind != LobbySeatKind.HOST && seat.kind != LobbySeatKind.GUEST }?.let { f -> { f(i) } })
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        if (isHost && autoStart) {
            Box(modifier = Modifier.breathing(intensity = 0.05f, periodMs = 1800)) {
                Text(text = "⏳", fontSize = 30.sp)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "منتظر حریفیم…\nروی یک وای‌فای یا هات‌اسپات باشید تا پیدات کنه",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        } else if (isHost) {
            KButton(text = "شروع بازی 🎮", enabled = canStart, onClick = onStart)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = hint ?: "همه روی یک وای‌فای یا هات‌اسپات باشید؛ صندلی‌های خالی موقع شروع با ربات پر می‌شه",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        } else {
            Box(modifier = Modifier.breathing(intensity = 0.05f, periodMs = 1800)) {
                Text(text = "⏳", fontSize = 30.sp)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "منتظر میزبانیم تا بازی رو شروع کنه…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
private fun LobbySeatRow(index: Int, seat: LobbySeat, onTap: (() -> Unit)? = null) {
    val (icon, label, dim) = when (seat.kind) {
        LobbySeatKind.HOST -> Triple("👑", seat.name, false)
        LobbySeatKind.GUEST -> Triple(if (seat.connected) "🟢" else "🔴", seat.name, !seat.connected)
        LobbySeatKind.BOT -> Triple("🤖", seat.name.ifBlank { "ربات" }, false)
        LobbySeatKind.EMPTY -> Triple("💺", if (onTap != null) "خالی — منتظر دوست (لمس: ربات)" else "خالی — منتظر دوست", true)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .kiPanel(kiShape(14.dp), borderWidth = 1.dp)
            .then(
                if (onTap != null) {
                    Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onTap() }
                } else Modifier,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = "${(index + 1).toPersianDigits()}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = icon, fontSize = 18.sp)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (dim) FontWeight.Normal else FontWeight.Bold,
            color = if (dim) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        seat.tag?.let {
            Text(text = it, style = MaterialTheme.typography.labelMedium, color = LocalGameAccent.current)
        }
        if (seat.kind == LobbySeatKind.GUEST && !seat.connected) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = "قطع شده", style = MaterialTheme.typography.labelSmall, color = kiExtras.danger)
        }
    }
}

/**
 * پرده‌ی «ارتباط قطع شد» روی بازی.
 * داخل [com.navidabbasian.kibord.core.ui.components.KiBackground] بعد از محتوای صفحه صدا زده می‌شود.
 */
@Composable
fun NetConnectionOverlays(
    net: NetUiState,
    onLeave: () -> Unit,
) {
    if (net.lostConnection) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
            contentAlignment = Alignment.Center,
        ) {
            TicketCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp),
                tilt = -1.5f,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BobbingEmoji(emoji = "📴", fontSize = 44.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "ارتباط با میزبان قطع شد!",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "وای‌فای رو چک کنید؛ اگر میزبان برگشت، دوباره با همون اسم بپیوندید",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    net.connectError?.let {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(text = it, style = MaterialTheme.typography.labelLarge, color = kiExtras.danger, textAlign = TextAlign.Center)
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    KButton(text = "باشه", onClick = onLeave)
                }
            }
        }
    }
}
