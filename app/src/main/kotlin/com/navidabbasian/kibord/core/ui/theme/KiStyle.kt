package com.navidabbasian.kibord.core.ui.theme

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp

/**
 * سبک بصری اپ — جدا از تیره/روشن بودن.
 *
 * - [SWISS]: مینیمال سوئیسی؛ سطوح تخت، گوشه‌های تیز، مشکی/سفید و یک قرمز. (پیش‌فرض)
 * - [CLASSIC]: همان ظاهر قدیمی بنفش پاستلی و حباب‌دار.
 */
enum class KiStyle(val key: String) {
    SWISS("swiss"),
    CLASSIC("classic");

    companion object {
        val Default = SWISS
        fun fromKey(key: String?): KiStyle = entries.find { it.key == key } ?: Default
    }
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
}

/** آیا سبک فعال سوئیسی است؟ (کامپوزیبل، مشترکِ همه‌ی کامپوننت‌ها) */
val isSwissStyle: Boolean
    @Composable get() = LocalKiStyle.current == KiStyle.SWISS

/**
 * گوشه‌ی گردِ سبک‌آگاه: در کلاسیک همان [RoundedCornerShape]، در سوئیسی تیز.
 * برای قابِ رابط (کارت، تراشه، دیالوگ) استفاده کنید؛ مهره‌ها و تخته‌ی بازی‌ها
 * که فرمِ فیزیکی دارند همچنان با [RoundedCornerShape] خودشان بمانند.
 */
fun kiShape(radius: Dp): Shape =
    if (KiStyleHolder.swiss) RectangleShape else RoundedCornerShape(radius)

/** مثل [kiShape] ولی با درصد (برای قرص‌ها): در سوئیسی تیز می‌شود */
fun kiShapePercent(percent: Int): Shape =
    if (KiStyleHolder.swiss) RectangleShape else RoundedCornerShape(percent)

/** «دایره»ی سبک‌آگاه برای قاب‌های رابط (شماره‌ی گام، نقطه، دکمه‌ی گرد): در سوئیسی مربع می‌شود */
val kiRound: Shape
    get() = if (KiStyleHolder.swiss) RectangleShape else androidx.compose.foundation.shape.CircleShape

/** کجیِ تزئینی (درجه): در سبک سوئیسی همیشه صفر — همه‌چیز تراز است */
fun kiTilt(degrees: Float): Float = if (KiStyleHolder.swiss) 0f else degrees

/** جابه‌جاییِ تزئینیِ پلکانی (چینشِ زیگزاگ): در سبک سوئیسی همه‌چیز تراز است */
fun Modifier.kiOffset(x: Dp = 0.dp, y: Dp = 0.dp): Modifier =
    if (KiStyleHolder.swiss) this else this.offset(x, y)
