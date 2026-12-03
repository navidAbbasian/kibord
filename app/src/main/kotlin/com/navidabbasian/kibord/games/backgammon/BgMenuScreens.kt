package com.navidabbasian.kibord.games.backgammon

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import com.navidabbasian.kibord.core.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navidabbasian.kibord.core.audio.LocalSoundManager
import com.navidabbasian.kibord.core.net.online.StoredOnlineRoom
import com.navidabbasian.kibord.core.ui.components.BobbingEmoji
import com.navidabbasian.kibord.core.ui.components.ChoiceBubble
import com.navidabbasian.kibord.core.ui.components.ConfettiOverlay
import com.navidabbasian.kibord.core.ui.components.GameHelpButton
import com.navidabbasian.kibord.core.ui.components.GlassCard
import com.navidabbasian.kibord.core.ui.components.KButton
import com.navidabbasian.kibord.core.ui.components.KButtonStyle
import com.navidabbasian.kibord.core.ui.components.ShareWinButton
import com.navidabbasian.kibord.core.ui.components.StickerTitle
import com.navidabbasian.kibord.core.ui.components.TicketCard
import com.navidabbasian.kibord.core.ui.theme.LocalGameAccent
import com.navidabbasian.kibord.core.ui.theme.kiExtras
import com.navidabbasian.kibord.core.util.toPersianDigits
import com.navidabbasian.kibord.games.backgammon.engine.BgPlayer
import com.navidabbasian.kibord.games.backgammon.engine.BgState
import com.navidabbasian.kibord.games.backgammon.engine.BgVariant


/** صفحه‌ی انتخاب روش: کلاسیک، هلندی، هایپرگامون (+ پیشنهاد ادامه‌ی بازی اینترنتیِ نیمه‌کاره) */
@Composable
internal fun BgVariantSelectScreen(
    state: BgUiState,
    onPick: (BgVariant) -> Unit,
    onResume: () -> Unit,
    onDiscardResume: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        GameHelpButton(gameId = "backgammon", modifier = Modifier.align(Alignment.TopStart))
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(32.dp))
            BobbingEmoji(emoji = "🎲", fontSize = 64.sp)
            Spacer(modifier = Modifier.height(12.dp))
            StickerTitle(text = "تخته‌نرد")
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "کدوم روش رو بازی می‌کنید؟",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(24.dp))
            state.resumable?.let { stored ->
                // بازی اینترنتی نیمه‌کاره: همین اول کار پیشنهاد ادامه بده
                BgResumeCard(
                    stored = stored,
                    busy = state.connecting,
                    error = state.connectError,
                    onResume = onResume,
                    onDiscard = onDiscardResume,
                )
                Spacer(modifier = Modifier.height(18.dp))
            }
            BgVariantCard(
                emoji = "🏛️",
                title = "تخته‌نرد کلاسیک",
                desc = "همون تخته‌ی همیشگی: چیدمان استاندارد، زدن و بستن و مارس!",
                onClick = { onPick(BgVariant.STANDARD) },
            )
            Spacer(modifier = Modifier.height(14.dp))
            BgVariantCard(
                emoji = "🌷",
                title = "تخته‌نرد هلندی",
                desc = "صفحه خالیه! اول باید هر ۱۵ مهره رو وارد کنی و تا مهره‌ای به خونه‌ت نرسه، حق زدن نداری.",
                onClick = { onPick(BgVariant.DUTCH) },
            )
            Spacer(modifier = Modifier.height(14.dp))
            BgVariantCard(
                emoji = "⚡",
                title = "هایپرگامون",
                desc = "فقط ۳ مهره برای هر نفر — کوتاه، تند و پرهیجان!",
                onClick = { onPick(BgVariant.HYPER) },
            )
            Spacer(modifier = Modifier.height(14.dp))
            BgVariantCard(
                emoji = "🏺",
                title = "تخته‌نرد ایرانی",
                desc = "بدون دوبل، دست به مهره — سگ‌مارس ۳ امتیازه!",
                onClick = { onPick(BgVariant.IRANI) },
            )
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
internal fun BgVariantCard(emoji: String, title: String, desc: String, onClick: () -> Unit) {
    val sound = LocalSoundManager.current
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        strong = true,
        onClick = { sound?.playButtonClick(); onClick() },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = emoji, fontSize = 36.sp)
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** کارتِ «بازی اینترنتی نیمه‌کاره داری» — ادامه بده یا بی‌خیال */
@Composable
internal fun BgResumeCard(
    stored: StoredOnlineRoom,
    busy: Boolean,
    error: String?,
    onResume: () -> Unit,
    onDiscard: () -> Unit,
) {
    TicketCard(modifier = Modifier.fillMaxWidth(), tilt = -1f) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "🔁 بازی اینترنتی نیمه‌کاره داری",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "اتاق ${stored.code} — ${if (stored.isHost) "میزبان بودی" else "مهمان بودی"}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            error?.let {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelLarge,
                    color = kiExtras.danger,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                KButton(
                    text = if (busy) "یه لحظه…" else "ادامه بده",
                    enabled = !busy,
                    onClick = onResume,
                    modifier = Modifier.weight(1f),
                )
                KButton(
                    text = "بی‌خیال",
                    style = KButtonStyle.Glass,
                    enabled = !busy,
                    onClick = onDiscard,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** انتخاب راه بازی و تنظیم مسابقه: طول مسابقه، ساعت، و همین گوشی یا شبکه */
@Composable
internal fun BgModeSelectScreen(
    state: BgUiState,
    onMatchLength: (Int) -> Unit,
    onClockMinutes: (Int) -> Unit,
    onLocal: () -> Unit,
    onNetwork: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(28.dp))
        BobbingEmoji(emoji = "🎲", fontSize = 52.sp)
        Spacer(modifier = Modifier.height(10.dp))
        StickerTitle(text = variantName(state.variant), fontSize = 26.sp)
        Spacer(modifier = Modifier.height(18.dp))

        // ---- مسابقه تا چند امتیاز؟ ----
        BgOptionChips(
            title = "تا چند امتیاز؟",
            options = BG_MATCH_LENGTHS,
            selected = state.matchLength,
            label = { if (it == 1) "تک‌دست" else it.toPersianDigits() },
            onSelect = onMatchLength,
        )
        // نرد ایرانی ساعت ندارد — وقت بازیکن‌ها آزاد است
        if (state.variant != BgVariant.IRANI) {
            Spacer(modifier = Modifier.height(12.dp))
            // ---- ساعت هر بازیکن ----
            BgOptionChips(
                title = "زمان هر بازیکن",
                options = BG_CLOCK_MINUTES,
                selected = state.clockMinutes,
                label = { if (it == 0) "بدون ساعت" else "${it.toPersianDigits()} دقیقه" },
                onSelect = onClockMinutes,
            )
        }

        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = "چطوری بازی می‌کنید؟",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(26.dp, Alignment.CenterHorizontally),
        ) {
            ChoiceBubble(
                main = "همین گوشی",
                sub = "دو نفر، نوبتی\nروی یک گوشی",
                emoji = "🤝",
                size = 148.dp,
                mainFontSize = 22.sp,
                tilt = -3f,
                onClick = onLocal,
            )
            ChoiceBubble(
                main = "دو گوشی",
                sub = "شبکه‌ی محلی\nیا اینترنتی",
                emoji = "📶",
                size = 148.dp,
                mainFontSize = 22.sp,
                tilt = 3f,
                phase = 1.5f,
                modifier = Modifier.kiOffset(y = 26.dp),
                onClick = onNetwork,
            )
        }
        Spacer(modifier = Modifier.height(48.dp))
    }
}

/** یک ردیف گزینه‌ی چیپی: عنوان و چند انتخاب که یکی روشن است */
@Composable
internal fun BgOptionChips(
    title: String,
    options: List<Int>,
    selected: Int,
    label: (Int) -> String,
    onSelect: (Int) -> Unit,
) {
    val sound = LocalSoundManager.current
    val accent = LocalGameAccent.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { opt ->
                val on = opt == selected
                Text(
                    text = label(opt),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                    color = if (on) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .background(
                            if (on) accent else kiExtras.glassStrong,
                            kiShape(14.dp),
                        )
                        .border(
                            1.dp,
                            if (on) accent else kiExtras.glassBorder,
                            kiShape(14.dp),
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            sound?.playButtonClick()
                            onSelect(opt)
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
    }
}

/** صفحه‌ی برنده: نتیجه (تکی/مارس/مارس کامل)، پز دادن و بازی دوباره */
@Composable
internal fun BgWinnerScreen(
    state: BgUiState,
    game: BgState,
    onPlayAgain: () -> Unit,
    onExitToHub: () -> Unit,
) {
    val winner = state.match.matchWinner ?: game.winner ?: return
    val winnerName = state.displayName(winner)
    val match = state.match
    Box(modifier = Modifier.fillMaxSize()) {
        ConfettiOverlay()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(48.dp))
            BobbingEmoji(emoji = "🏆", fontSize = 64.sp)
            Spacer(modifier = Modifier.height(12.dp))
            StickerTitle(text = if (match.length > 1) "$winnerName مسابقه رو برد!" else "$winnerName برد!")
            Spacer(modifier = Modifier.height(12.dp))
            if (match.length > 1) {
                // مسابقه‌ی چندامتیازی: نتیجه‌ی کل مسابقه
                Text(
                    text = "نتیجه‌ی مسابقه تا ${match.length.toPersianDigits()}: " +
                        "${match.score(winner).toPersianDigits()} – ${match.score(winner.opponent).toPersianDigits()}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "دست آخر: ${bgGameEndLabel(match, game)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            } else {
                Text(
                    text = "نتیجه: ${bgGameEndLabel(match, game)}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
            }
            if (state.isNetPlay) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (state.myPlayer == winner) "دمت گرم، بردی! 🎉" else "این دست مالِ حریف بود — تلافی کن!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            ShareWinButton(
                gameId = "backgammon",
                gameTitle = "تخته‌نرد",
                gameEmoji = "🎲",
                winnerText = winnerName,
                scoreLines = listOf(BgPlayer.WHITE, BgPlayer.BLACK).map { p ->
                    state.displayName(p) to if (match.length > 1) {
                        "${match.score(p).toPersianDigits()} امتیاز"
                    } else {
                        "${game.borneOff(p).toPersianDigits()} مهره خارج"
                    }
                },
                winnerNames = listOf(winnerName),
            )
            Spacer(modifier = Modifier.height(12.dp))
            KButton(
                text = if (state.netRole == BgNetRole.CLIENT) "دوباره بازی؟ از میزبان بخواه 🔁" else "دوباره بازی 🔁",
                onClick = onPlayAgain,
            )
            Spacer(modifier = Modifier.height(10.dp))
            KButton(text = "بازگشت به خانه", style = KButtonStyle.Glass, onClick = onExitToHub)
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

