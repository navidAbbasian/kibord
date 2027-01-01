package com.navidabbasian.kibord.core.ui.components

import com.navidabbasian.kibord.core.ui.theme.illustratedSurface
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.navidabbasian.kibord.core.ui.theme.bestContent
import com.navidabbasian.kibord.core.ui.theme.kiExtras
import com.navidabbasian.kibord.core.ui.theme.kiHardShadow
import com.navidabbasian.kibord.core.ui.theme.kiSkin
import com.navidabbasian.kibord.core.ui.theme.shadowColor

/**
 * سطحِ «پوسته‌دار» مشترک رترو و پاتوق: سایه‌ی سخت + رنگ تخت + قابِ ضخیمِ جوهری.
 * همه‌ی المان‌های دست‌ساز (کاشی، ژتون، تراشه، فیلد، ...) به‌جای ساختنِ دوباره‌ی این سه
 * لایه از همین استفاده می‌کنند تا هر دو سبک در سراسر اپ یکدست بمانند.
 *
 * [pressed] سطح را به اندازه‌ی سایه به سمت پایین-راست می‌خواباند (مثل دکمه‌ی فیزیکی).
 * سایه از لایه‌ی بیرونیِ [offset] نمی‌گذرد؛ پس برای جلوگیری از بریده‌شدن، دور المان کمی فضا بگذارید.
 */
@Composable
fun Modifier.skinSurface(
    shape: Shape,
    fill: Color,
    border: Color = kiExtras.glassBorderStrong,
    borderWidth: Dp = kiSkin.borderWidth,
    shadowOffset: Dp = kiSkin.shadowOffset,
    shadow: Color = kiExtras.shadowColor,
    pressed: Boolean = false,
): Modifier {
    val rest = if (pressed || kiSkin.shadowOffset == 0.dp) 0.dp else shadowOffset
    return this
        .kiHardShadow(shape, shadow, rest)
        .background(fill, shape)
        .border(minOf(kiSkin.borderWidth, borderWidth), border, shape)
}

/** متنِ خوانا روی یک رنگ در سبک‌های پوسته‌دار: همان بیشترین کنتراست بین مشکی و سفید */
fun onSkin(fill: Color): Color = bestContent(fill)

/**
 * ظاهرِ کارتِ یک بازی (کاشی هاب، ردیف «بازی‌های بیشتر»، کارت آموزش، ...). کلاسیک گرادیان اکسنتِ
 * بازی با متن سفید است؛ رترو/پاتوق اکسنت را به پالتِ سبک نگاشت می‌کنند و کارتِ تخت با قابِ
 * ضخیم و سایه‌ی سخت می‌سازند. هر کارتِ بازی باید از همین استفاده کند تا هیچ صفحه‌ای جا نماند.
 */
@androidx.compose.runtime.Immutable
data class GameCardLook(
    val skinned: Boolean,
    /** رنگ اکسنتِ مؤثر (در پوسته‌دارها نگاشت‌شده به پالت) */
    val accent: Color,
    val fillBrush: androidx.compose.ui.graphics.Brush,
    /** رنگ متن و آیکون روی کارت */
    val onCard: Color,
)

@Composable
fun rememberGameCardLook(accent: Color, accentDark: Color): GameCardLook {
    val skinned = com.navidabbasian.kibord.core.ui.theme.isSkinnedStyle
    val mapped = com.navidabbasian.kibord.core.ui.theme.gameAccentFor(accent)
    return if (skinned) {
        GameCardLook(true, mapped, androidx.compose.ui.graphics.Brush.linearGradient(listOf(mapped, mapped)), bestContent(mapped))
    } else {
        GameCardLook(
            skinned = false,
            accent = accent,
            fillBrush = androidx.compose.ui.graphics.Brush.linearGradient(
                listOf(androidx.compose.ui.graphics.lerp(accent, Color.White, 0.10f), accent, accentDark)
            ),
            onCard = Color.White,
        )
    }
}

/**
 * سطح کارتِ بازی: پوسته‌دار → سایه‌ی سخت + رنگ تخت + قابِ ضخیم؛ کلاسیک → گرادیان با قابِ سفیدِ محو.
 * کاشی‌های پوسته‌دار برای نمایش سایه به [kiSkin.shadowOffset] فضای راست/پایین نیاز دارند؛
 * [Modifier.gameCardInset] را روی والدِ کاشی بگذارید.
 */
@Composable
fun Modifier.gameCardSurface(look: GameCardLook, shape: Shape, pressed: Boolean = false): Modifier =
    if (look.skinned) {
        this.skinSurface(shape, look.accent, pressed = pressed)
    } else {
        this.illustratedSurface(shape)
            .clip(shape)
            .background(look.fillBrush, shape)
            .border(2.5.dp, Color.White.copy(alpha = 0.4f), shape)
    }

/**
 * پنل رابط (ردیف تنظیمات، کارت اطلاعات، فیلد، ...): کلاسیک = زمینه‌ی شیشه‌ای + قاب مویی؛
 * رترو/پاتوق = [skinSurface]. [highlight] قابِ رنگی می‌دهد (مثلاً گزینه‌ی روشن).
 * در پوسته‌دارها سایه‌ی سخت پایین-راست بیرون از کادر می‌افتد؛ والد باید کمی فضا بدهد.
 */
@Composable
fun Modifier.kiPanel(
    shape: Shape,
    strong: Boolean = true,
    highlight: Color? = null,
    borderWidth: Dp = 1.5.dp,
    /** کلاسیک: قابِ مویی بکشد؟ (برای المان‌هایی که قبلاً فقط زمینه‌ی شیشه‌ای داشتند false) */
    classicBorder: Boolean = true,
): Modifier {
    val extras = kiExtras
    val fill = if (strong) extras.glassStrong else extras.glass
    return if (com.navidabbasian.kibord.core.ui.theme.isSkinnedStyle) {
        this.skinSurface(shape, fill, border = highlight ?: extras.glassBorderStrong)
    } else if (classicBorder) {
        this.illustratedSurface(shape).background(fill, shape).border(borderWidth, highlight ?: extras.glassBorder, shape)
    } else {
        this.illustratedSurface(shape).background(fill, shape)
    }
}

/**
 * «ظرف آیکن»: مربع/نگین کوچکِ رنگی پشت یک ایموجی یا آیکن. پوسته‌دار → [skinSurface] با شکل سبک،
 * کلاسیک → [classicShape] با زمینه‌ی [classicBrush].
 */
@Composable
fun Modifier.kiBadge(
    fill: Color,
    classicShape: Shape,
    classicBrush: androidx.compose.ui.graphics.Brush? = null,
    cornerDp: Dp = 12.dp,
): Modifier = if (com.navidabbasian.kibord.core.ui.theme.isSkinnedStyle) {
    this.skinSurface(
        com.navidabbasian.kibord.core.ui.theme.kiShape(cornerDp), fill,
        borderWidth = 2.dp, shadowOffset = 2.dp,
    )
} else {
    this.illustratedSurface(classicShape).background(classicBrush ?: androidx.compose.ui.graphics.Brush.linearGradient(listOf(fill, fill)), classicShape)
}

/**
 * تراشه‌ی انتخاب رترو/پاتوق (۲ تیم / ۳ تیم، «آسان/سخت»، دسته‌ها، ...): قرصِ قاب‌دار؛ گزینه‌ی
 * انتخاب‌شده اکسنت می‌گیرد و سایه‌ی سخت دارد، بقیه تخت‌اند. همه‌ی تراشه‌های دست‌سازِ بازی‌ها
 * در سبک‌های پوسته‌دار به همین برمی‌گردند تا یکدست بمانند.
 */
@Composable
fun KiPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = com.navidabbasian.kibord.core.ui.theme.LocalGameAccent.current,
    fontSize: androidx.compose.ui.unit.TextUnit = 14.sp,
) {
    val extras = kiExtras
    val sound = com.navidabbasian.kibord.core.audio.LocalSoundManager.current
    val shape = com.navidabbasian.kibord.core.ui.theme.kiShapePercent(50)
    val fill = if (selected) accent else extras.glassStrong
    val fg = if (selected) bestContent(accent) else androidx.compose.material3.MaterialTheme.colorScheme.onSurface
    androidx.compose.material3.Text(
        text = text,
        fontSize = fontSize,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        color = fg,
        maxLines = 1,
        modifier = modifier
            .padding(end = 3.dp, bottom = 3.dp)
            .skinSurface(shape, fill, borderWidth = 2.dp, shadowOffset = if (selected) 3.dp else 0.dp)
            .clickable(
                interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
            ) {
                sound?.playButtonClick()
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/**
 * کاشیِ رنگی دست‌ساز (آواتار بازیکن، کاشی حرف/خانه، نشان امتیاز، ...). کلاسیک = گرادیان [classicBrush]
 * روی [classicShape] با قابِ نیمه‌شفاف؛ رترو/پاتوق = رنگ تختِ [fill] با قابِ جوهری و سایه‌ی سخت.
 * متنِ روی آن را با [tileTextColor] بگیرید تا در هر دو سبک خوانا بماند.
 * در پوسته‌دارها سایه به راست/پایین بیرون می‌زند؛ والد کمی فضا بدهد.
 */
@Composable
fun Modifier.kiTile(
    fill: Color,
    classicShape: Shape,
    classicBrush: androidx.compose.ui.graphics.Brush? = null,
    classicBorder: Color = Color.White.copy(alpha = 0.5f),
    classicBorderWidth: Dp = 2.dp,
    cornerDp: Dp = 14.dp,
    shadowOffset: Dp = 3.dp,
    pressed: Boolean = false,
): Modifier = if (com.navidabbasian.kibord.core.ui.theme.isSkinnedStyle) {
    this.skinSurface(
        com.navidabbasian.kibord.core.ui.theme.kiShape(cornerDp), fill,
        borderWidth = 2.5.dp, shadowOffset = shadowOffset, pressed = pressed,
    )
} else {
    this
        .illustratedSurface(classicShape).background(classicBrush ?: androidx.compose.ui.graphics.Brush.linearGradient(listOf(fill, fill)), classicShape)
        .border(classicBorderWidth, classicBorder, classicShape)
}

/** رنگ متن روی [kiTile]: کلاسیک سفید (مثل قبل)، پوسته‌دارها بیشترین کنتراست با [fill] */
@Composable
fun tileTextColor(fill: Color): Color =
    if (com.navidabbasian.kibord.core.ui.theme.isSkinnedStyle) bestContent(fill) else Color.White
