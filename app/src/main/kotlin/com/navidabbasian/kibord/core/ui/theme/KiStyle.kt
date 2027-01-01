package com.navidabbasian.kibord.core.ui.theme

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** ظاهر مستقل از انتخاب حالت روشن یا تیره است. */
enum class KiStyle(val key: String) {
    PATOGH("patogh"),
    RETRO("retro"),
    CLASSIC("classic"),
    CLAY("clay"),
    COMIC("comic");

    val illustrated get() = this != PATOGH

    val skinned: Boolean get() = this != CLASSIC

    companion object {
        val Default = PATOGH

        /** کلیدِ ذخیره‌شده‌ی سبک‌های حذف‌شده (swiss, graffiti) و هر مقدار ناشناخته به پیش‌فرض برمی‌گردد */
        fun fromKey(key: String?): KiStyle = entries.find { it.key == key } ?: Default
    }
}

/** زمینه‌ی تمام‌صفحه */
enum class KiBackdrop { SOFT, SUNBURST, PLAIN, HALFTONE, WARM }

/**
 * توکن‌های ظاهری یک سبک که کامپوننت‌های مشترک از آن‌ها می‌خوانند — به‌جای
 * `if (style == ...)` پراکنده، هر سبک یک بار این‌جا توصیف می‌شود.
 */
@Immutable
data class KiSkin(
    /** ضریب شعاع گوشه‌ها نسبت به ظاهر کلاسیک */
    val radiusScale: Float,
    /** ضخامت قاب کارت‌ها و دکمه‌ها (۰ = همان قاب مویی قدیمی) */
    val borderWidth: Dp,
    /** جابه‌جایی سایه‌ی سخت (۰ = بدون سایه‌ی سخت) */
    val shadowOffset: Dp,
    /** ضریب کجیِ تزئینی؛ صفر یعنی همه‌چیز تراز */
    val tiltScale: Float,
    val backdrop: KiBackdrop,
)

fun skinOf(style: KiStyle): KiSkin = when (style) {
    KiStyle.CLAY -> KiSkin(1.25f, 1.dp, 2.dp, 0f, KiBackdrop.WARM)
    KiStyle.COMIC -> KiSkin(.68f, 2.dp, 3.dp, .45f, KiBackdrop.HALFTONE)
    KiStyle.CLASSIC -> KiSkin(1f, 0.dp, 0.dp, 1f, KiBackdrop.SOFT)
    KiStyle.RETRO -> KiSkin(0.7f, 3.dp, 4.dp, 0.4f, KiBackdrop.SUNBURST)
    KiStyle.PATOGH -> KiSkin(1f, 1.dp, 0.dp, 0f, KiBackdrop.PLAIN)
}

val LocalKiStyle = staticCompositionLocalOf { KiStyle.Default }

/**
 * نسخه‌ی غیرکامپوزیِ سبک فعال، برای سازنده‌های شکلِ ساده (مثل [kiShape]) که
 * بیرون از کامپوزیشن صدا زده می‌شوند. فقط [KiBordTheme] مقدارش را تنظیم می‌کند
 * و چون با تغییر سبک کل درخت دوباره ساخته می‌شود، همیشه با کامپوزیشن هم‌خوان است.
 */
object KiStyleHolder {
    @Volatile
    var current: KiStyle = KiStyle.Default
    val skin: KiSkin get() = skinOf(current)
}

/** آیا سبک فعال یکی از سبک‌های پوسته‌دار (رترو/پاتوق) است؟ */
val isSkinnedStyle: Boolean
    @Composable get() = LocalKiStyle.current.skinned

/** توکن‌های ظاهریِ سبک فعال (کامپوزیبل) */
val kiSkin: KiSkin
    @Composable get() = skinOf(LocalKiStyle.current)

fun kiShape(radius: Dp): Shape = RoundedCornerShape(radius * KiStyleHolder.skin.radiusScale)
fun kiShapePercent(percent: Int): Shape = RoundedCornerShape(percent)
val kiRound: Shape get() = CircleShape

fun kiTilt(degrees: Float): Float = degrees * KiStyleHolder.skin.tiltScale

/** جابه‌جاییِ تزئینیِ پلکانی (چینشِ زیگزاگ): در سبک تراز (پاتوق) حذف می‌شود */
fun Modifier.kiOffset(x: Dp = 0.dp, y: Dp = 0.dp): Modifier =
    if (KiStyleHolder.skin.tiltScale == 0f) this else this.offset(x, y)

/**
 * سایه‌ی سخت: همان شکل، به رنگ [color] و به‌اندازه‌ی [offset] به پایین-راست جابه‌جا شده،
 * پشتِ محتوا کشیده می‌شود. فضای چیدمان اشغال نمی‌کند (روی لبه‌ی والد می‌افتد).
 */
fun Modifier.kiHardShadow(shape: Shape, color: Color, offset: Dp): Modifier =
    if (KiStyleHolder.current.illustrated) illustratedSurface(shape, offset)
    else if (offset <= 0.dp) this else this.drawBehind {
        val outline = shape.createOutline(size, layoutDirection, this)
        val o = offset.toPx()
        translate(o, o) { fillOutline(outline, color) }
    }

/** پر کردنِ یک [Outline] با رنگ تخت */
private fun DrawScope.fillOutline(outline: Outline, color: Color) {
    when (outline) {
        is Outline.Rectangle -> drawRect(color, outline.rect.topLeft, outline.rect.size)
        is Outline.Rounded -> {
            val r = outline.roundRect
            val path = Path().apply { addRoundRect(r) }
            drawPath(path, color)
        }
        is Outline.Generic -> drawPath(outline.path, color)
    }
}

/** Board dyes are independent of light/dark mode for legible pieces. */
internal fun boardColor(patogh: Long, retro: Long, classic: Long, clay: Long, comic: Long): Color = Color(
    when (KiStyleHolder.current) {
        KiStyle.CLAY -> clay
        KiStyle.PATOGH -> patogh
        KiStyle.COMIC -> comic
        KiStyle.RETRO -> retro
        KiStyle.CLASSIC -> classic
    }
)

internal fun dieColor(base:Long, clay:Long, comic:Long) = when (base) {
    0xFFF3E7C8,0xFFF3F0E7 -> boardColor(base,0xFFFFE3AB,0xFFE6D7FF,clay,comic)
    0xFF3A2A1F,0xFF191919 -> boardColor(base,0xFF4C281A,0xFF402478,clay,comic)
    else -> boardColor(base,base,base,clay,comic)
}
