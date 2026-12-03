package com.navidabbasian.kibord.hub

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import com.navidabbasian.kibord.core.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navidabbasian.kibord.core.audio.LocalSoundManager
import com.navidabbasian.kibord.core.ui.components.KiIcon
import com.navidabbasian.kibord.core.ui.components.KiIcons
import com.navidabbasian.kibord.core.ui.components.KiLogoMark
import com.navidabbasian.kibord.core.ui.components.KiWordmark
import com.navidabbasian.kibord.core.ui.components.monochrome
import com.navidabbasian.kibord.core.ui.components.readableOn
import com.navidabbasian.kibord.core.ui.theme.SwissInk
import com.navidabbasian.kibord.core.ui.theme.SwissPaper
import com.navidabbasian.kibord.core.ui.theme.SwissRed
import com.navidabbasian.kibord.core.ui.theme.SwissStone
import com.navidabbasian.kibord.core.ui.theme.brandAccent
import com.navidabbasian.kibord.core.ui.theme.kiExtras
import com.navidabbasian.kibord.core.util.toPersianDigits

/**
 * هاب سوئیسی: همان چیدمان آشنا (کلمز تمام‌عرض + دو ستون) ولی با بلوک‌های رنگیِ تخت،
 * آیکون خطی به‌جای ایموجی، و تایپوگرافی درشت. هیچ گردی، سایه‌ای یا حرکتِ تزئینی در کار نیست.
 */
@Composable
internal fun SwissHubScreen(onOpenGame: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(10.dp))
        SwissHeader(
            onTeamPicker = { onOpenGame(Routes.TEAM_PICKER) },
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "امشب کدومو بازی کنیم؟",
            style = MaterialTheme.typography.labelMedium,
            fontSize = 12.5.sp,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(scheme.onBackground))
        Spacer(modifier = Modifier.height(12.dp))

        Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
            // قهرمان: کلمز
            Box(modifier = Modifier.fillMaxWidth().weight(0.28f)) {
                SwissGameTile(game = gameCatalog[0], index = 0, big = true, onOpenGame = onOpenGame)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth().weight(0.72f)) {
                // ستون راست: دُور + اسم‌فامیل
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        SwissGameTile(game = gameCatalog[1], index = 1, onOpenGame = onOpenGame)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        SwissGameTile(game = gameCatalog[3], index = 3, onOpenGame = onOpenGame)
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                // ستون چپ: گنده‌گوی بلند + «بازی‌های بیشتر» مربع
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        SwissGameTile(game = gameCatalog[2], index = 2, onOpenGame = onOpenGame)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f)) {
                        SwissMoreTile(onOpenGame = onOpenGame)
                    }
                }
            }
        }
        // جای نوار ناوبری
        Spacer(modifier = Modifier.navigationBarsPadding().height(SwissNavReserve))
    }
}

/** ارتفاعِ رزروشده‌ی پایین صفحه برای نوار ناوبری سوئیسی */
internal val SwissNavReserve = 76.dp

/** سربرگ: دکمه‌ی تیم‌چین (راست) + نشان و نام (وسط) */
@Composable
internal fun SwissHeader(
    onTeamPicker: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxWidth().height(44.dp)) {
        Row(
            modifier = Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically
        ) {
            KiLogoMark(width = 36.dp)
            Spacer(modifier = Modifier.width(10.dp))
            KiWordmark(fontSize = 26.sp)
        }
        if (onTeamPicker != null) {
            TeamPickerButton(
                modifier = Modifier.align(Alignment.CenterStart),
                onClick = onTeamPicker,
            )
        }
    }
}

/** نمای رنگیِ یک کاشی: زمینه، رنگ متن و (اختیاری) قابِ ضخیم */
private data class TileLook(val fill: Color, val fg: Color, val border: Color?, val iconTint: Color)

@Composable
private fun tileLook(index: Int): TileLook {
    val dark = kiExtras.isDark
    val ink = SwissInk
    val paper = Color(0xFFF5F5F3)
    return when (index) {
        0 -> TileLook(SwissRed, Color.White, null, Color.White)
        1 -> if (dark) TileLook(paper, ink, null, ink) else TileLook(ink, Color.White, null, Color.White)
        2 -> if (dark) TileLook(Color(0xFF2A2A2A), paper, null, paper) else TileLook(SwissStone, ink, null, ink)
        3 -> if (dark) TileLook(MaterialTheme.colorScheme.background, paper, paper, paper)
        else TileLook(SwissPaper, ink, ink, ink)
        else -> if (dark) TileLook(MaterialTheme.colorScheme.background, paper, paper, SwissRed)
        else TileLook(SwissPaper, ink, ink, SwissRed)
    }
}

@Composable
private fun SwissGameTile(
    game: GameInfo,
    index: Int,
    onOpenGame: (String) -> Unit,
    big: Boolean = false,
) {
    val look = tileLook(index)
    SwissTileBase(
        look = look,
        number = (index + 1),
        icon = KiIcons.forGame(game.id),
        title = game.title,
        titleSize = if (big) 30.sp else 21.sp,
        tagline = game.tagline,
        taglineLines = if (big) 2 else 3,
        footer = game.players,
        iconSize = if (big) 34.dp else 28.dp,
        onClick = { game.route?.let(onOpenGame) },
    )
}

@Composable
private fun SwissMoreTile(onOpenGame: (String) -> Unit) {
    SwissTileBase(
        look = tileLook(4),
        number = 5,
        icon = KiIcons.Grid,
        title = "بازی‌های بیشتر",
        titleSize = 19.sp,
        tagline = null,
        taglineLines = 0,
        footer = "${moreGamesCatalog.size.toPersianDigits()} بازی",
        iconSize = 30.dp,
        footerAccent = true,
        onClick = { onOpenGame(Routes.MORE_GAMES) },
    )
}

@Composable
private fun SwissTileBase(
    look: TileLook,
    number: Int,
    icon: ImageVector?,
    title: String,
    titleSize: androidx.compose.ui.unit.TextUnit,
    tagline: String?,
    taglineLines: Int,
    footer: String,
    iconSize: Dp,
    onClick: () -> Unit,
    footerAccent: Boolean = false,
) {
    val sound = LocalSoundManager.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val fill = if (pressed) lerp(look.fill, Color.Black, 0.12f) else look.fill

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(fill, RectangleShape)
            .then(if (look.border != null) Modifier.border(2.dp, look.border, RectangleShape) else Modifier)
            .clickable(interactionSource = interaction, indication = null) {
                sound?.playButtonClick()
                onClick()
            }
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.Start
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                if (icon != null) KiIcon(icon = icon, tint = look.iconTint, size = iconSize)
                else Spacer(modifier = Modifier.size(iconSize))
                Text(
                    text = number.toPersianDigits().padStart(2, '۰'),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = look.fg.copy(alpha = 0.75f),
                )
            }
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = title,
                    fontSize = titleSize,
                    fontWeight = FontWeight.Black,
                    color = look.fg,
                    maxLines = 1,
                    lineHeight = titleSize * 1.25f,
                )
                if (tagline != null) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = tagline,
                        style = MaterialTheme.typography.labelMedium,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = look.fg.copy(alpha = 0.88f),
                        maxLines = taglineLines,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = footer,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (footerAccent) readableOn(SwissRed, Color.White, Color.White) else look.fg,
                    maxLines = 1,
                    modifier = Modifier
                        .background(
                            if (footerAccent) SwissRed else look.fg.copy(alpha = 0.16f),
                            RectangleShape
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}
