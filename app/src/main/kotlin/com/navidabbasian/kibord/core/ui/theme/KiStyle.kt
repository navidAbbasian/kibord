package com.navidabbasian.kibord.core.ui.theme

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * سبک بصری اپ — جدا از تیره/روشن بودن.
 *
 * - [SWISS]: مینیمال سوئیسی؛ سطوح تخت، گوشه‌های تیز، مشکی/سفید و یک قرمز. (پیش‌فرض)
 * - [CLASSIC]: همان ظاهر قدیمی بنفش پاستلی و حباب‌دار.
 * - [RETRO]: دهه‌ی ۷۰؛ کاغذ کرم، قاب قهوه‌ایِ ضخیم، سایه‌ی سخت و پرتوهای خورشیدی.
 * - [PIXEL]: ۸ بیتی؛ گوشه‌های پله‌ای، قاب ضخیم، سایه‌ی سخت و زمینه‌ی خانه‌خانه.
 * - [GRAFFITI]: خیابانی؛ دیوار آجری، اسپریِ نئونی، گوشه‌های بریده و کج‌شدنِ بیشتر.
 */
enum class KiStyle(val key: String) {
    SWISS("swiss"),
    CLASSIC("classic"),
    RETRO("retro"),
    PIXEL("pixel"),
    GRAFFITI("graffiti");

    /** سبک‌های «پوسته‌دار»: قابِ ضخیم + سایه‌ی سخت + پالت و زمینه‌ی اختصاصی (همه‌ی نسخه‌ی کلاسیکِ چیدمان را حفظ می‌کنند) */
    val skinned: Boolean get() = this == RETRO || this == PIXEL || this == GRAFFITI

    companion object {
        val Default = SWISS
        fun fromKey(key: String?): KiStyle = entries.find { it.key == key } ?: Default
    }
}

/** نوع گوشه‌ی قاب‌های رابط */
enum class KiShapeKind { ROUND, SQUARE, PIXEL, CUT }

/** زمینه‌ی تمام‌صفحه */
enum class KiBackdrop { SOFT, FLAT, SUNBURST, PIXEL_GRID, BRICK_WALL }

/**
 * توکن‌های ظاهری یک سبک که کامپوننت‌های مشترک از آن‌ها می‌خوانند — به‌جای
 * `if (style == ...)` پراکنده، هر سبک یک بار این‌جا توصیف می‌شود.
 */
@Immutable
data class KiSkin(
    val shapeKind: KiShapeKind,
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
    KiStyle.SWISS -> KiSkin(KiShapeKind.SQUARE, 0f, 0.dp, 0.dp, 0f, KiBackdrop.FLAT)
    KiStyle.CLASSIC -> KiSkin(KiShapeKind.ROUND, 1f, 0.dp, 0.dp, 1f, KiBackdrop.SOFT)
    KiStyle.RETRO -> KiSkin(KiShapeKind.ROUND, 0.7f, 3.dp, 4.dp, 0.4f, KiBackdrop.SUNBURST)
    KiStyle.PIXEL -> KiSkin(KiShapeKind.PIXEL, 0f, 3.dp, 4.dp, 0f, KiBackdrop.PIXEL_GRID)
    KiStyle.GRAFFITI -> KiSkin(KiShapeKind.CUT, 0.55f, 3.dp, 5.dp, 1.6f, KiBackdrop.BRICK_WALL)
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
    val swiss: Boolean get() = current == KiStyle.SWISS
    val skin: KiSkin get() = skinOf(current)
}

/** آیا سبک فعال سوئیسی است؟ (کامپوزیبل، مشترکِ همه‌ی کامپوننت‌ها) */
val isSwissStyle: Boolean
    @Composable get() = LocalKiStyle.current == KiStyle.SWISS

/** آیا سبک فعال یکی از سبک‌های پوسته‌دار (رترو/پیکسلی/گرافیتی) است؟ */
val isSkinnedStyle: Boolean
    @Composable get() = LocalKiStyle.current.skinned

/** توکن‌های ظاهریِ سبک فعال (کامپوزیبل) */
val kiSkin: KiSkin
    @Composable get() = skinOf(LocalKiStyle.current)

/**
 * شکل پله‌ای ۸ بیتی: هر گوشه با [steps] پله‌ی [unit] بریده می‌شود، پس لبه‌ها
 * «پیکسلی» دیده می‌شوند. روی قاب (border) و پس‌زمینه یکسان کار می‌کند.
 */
class PixelShape(private val unit: Dp = 3.dp, private val steps: Int = 2) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        // پله‌ها نباید از نصف کوچک‌ترین ضلع بیشتر شوند
        val u = minOf(with(density) { unit.toPx() }, minOf(w, h) / (2f * steps)).coerceAtLeast(0f)
        val n = steps
        val p = Path()
        // گوشه‌ی بالا-چپ: از لبه‌ی چپ بالا می‌رویم تا لبه‌ی بالا
        p.moveTo(0f, n * u)
        var x = 0f
        var y = n * u
        repeat(n) { x += u; p.lineTo(x, y); y -= u; p.lineTo(x, y) }
        // لبه‌ی بالا → گوشه‌ی بالا-راست
        p.lineTo(w - n * u, 0f)
        x = w - n * u; y = 0f
        repeat(n) { x += u; p.lineTo(x, y); y += u; p.lineTo(x, y) }
        // لبه‌ی راست → گوشه‌ی پایین-راست
        p.lineTo(w, h - n * u)
        x = w; y = h - n * u
        repeat(n) { y += u; p.lineTo(x, y); x -= u; p.lineTo(x, y) }
        // لبه‌ی پایین → گوشه‌ی پایین-چپ
        p.lineTo(n * u, h)
        x = n * u; y = h
        repeat(n) { x -= u; p.lineTo(x, y); y -= u; p.lineTo(x, y) }
        p.close()
        return Outline.Generic(p)
    }
}

/**
 * گوشه‌ی گردِ سبک‌آگاه: کلاسیک همان [RoundedCornerShape]، سوئیسی تیز، رترو کمی کم‌گردتر،
 * پیکسلی پله‌ای و گرافیتی بریده. برای قابِ رابط (کارت، تراشه، دیالوگ) استفاده کنید؛
 * مهره‌ها و تخته‌ی بازی‌ها که فرمِ فیزیکی دارند با [RoundedCornerShape] خودشان بمانند.
 */
fun kiShape(radius: Dp): Shape {
    val skin = KiStyleHolder.skin
    return when (skin.shapeKind) {
        KiShapeKind.SQUARE -> RectangleShape
        KiShapeKind.ROUND -> RoundedCornerShape(radius * skin.radiusScale)
        KiShapeKind.PIXEL -> PixelShape(steps = if (radius >= 18.dp) 3 else 2)
        KiShapeKind.CUT -> CutCornerShape(radius * skin.radiusScale)
    }
}

/** مثل [kiShape] ولی با درصد (برای قرص‌ها) */
fun kiShapePercent(percent: Int): Shape {
    val skin = KiStyleHolder.skin
    return when (skin.shapeKind) {
        KiShapeKind.SQUARE -> RectangleShape
        KiShapeKind.ROUND -> RoundedCornerShape(percent)
        KiShapeKind.PIXEL -> PixelShape(steps = 3)
        KiShapeKind.CUT -> CutCornerShape(percent)
    }
}

/** «دایره»ی سبک‌آگاه برای قاب‌های رابط (شماره‌ی گام، نقطه، دکمه‌ی گرد) */
val kiRound: Shape
    get() = when (KiStyleHolder.skin.shapeKind) {
        KiShapeKind.SQUARE -> RectangleShape
        KiShapeKind.ROUND -> CircleShape
        KiShapeKind.PIXEL -> PixelShape(unit = 2.dp, steps = 2)
        KiShapeKind.CUT -> CutCornerShape(percent = 30)
    }

/** کجیِ تزئینی (درجه): در سوئیسی و پیکسلی صفر، در گرافیتی بیشتر از کلاسیک */
fun kiTilt(degrees: Float): Float = degrees * KiStyleHolder.skin.tiltScale

/** جابه‌جاییِ تزئینیِ پلکانی (چینشِ زیگزاگ): در سبک‌های تراز (سوئیسی، پیکسلی) حذف می‌شود */
fun Modifier.kiOffset(x: Dp = 0.dp, y: Dp = 0.dp): Modifier =
    if (KiStyleHolder.skin.tiltScale == 0f) this else this.offset(x, y)

/**
 * سایه‌ی سخت: همان شکل، به رنگ [color] و به‌اندازه‌ی [offset] به پایین-راست جابه‌جا شده،
 * پشتِ محتوا کشیده می‌شود. فضای چیدمان اشغال نمی‌کند (روی لبه‌ی والد می‌افتد).
 */
fun Modifier.kiHardShadow(shape: Shape, color: Color, offset: Dp): Modifier =
    if (offset <= 0.dp) this else this.drawBehind {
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
