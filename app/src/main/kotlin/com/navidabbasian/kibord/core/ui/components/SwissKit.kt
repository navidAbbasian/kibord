package com.navidabbasian.kibord.core.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * ابزارهای مشترک سبک سوئیسی: ایموجی در این سبک تک‌رنگ می‌شود و از متن دکمه‌ها
 * و تیترها حذف می‌شود تا ظاهر بزرگسالانه و یکدست بماند.
 */

// ایموجی‌های واقعی: بلوک‌های ایموجی (U+1F000..1FAFF؛ در جاوا باید با کدپوینت نوشته شود نه جفتِ سروگیت)، نمادهایی که
// ذاتاً ایموجی‌اند، و هر نمادِ متنی که با انتخاب‌گر ایموجی (FE0F) دنبال شده باشد.
// عمداً علامت‌های متنیِ ساده مثل ✓ ★ ▼ ‹ دست نمی‌خورند تا رابط بتواند از آن‌ها استفاده کند.
private val EMOJI_REGEX = Regex(
    "[\\u231A\\u231B\\u23E9-\\u23F3\\u23F8-\\u23FA\\u25FD\\u25FE\\u2614\\u2615\\u2648-\\u2653\\u267F\\u2693" +
        "\\u26A1\\u26AA\\u26AB\\u26BD\\u26BE\\u26C4\\u26C5\\u26CE\\u26D4\\u26EA\\u26F2\\u26F3\\u26F5\\u26FA\\u26FD" +
        "\\u2705\\u270A\\u270B\\u2728\\u274C\\u274E\\u2753-\\u2755\\u2757\\u2795-\\u2797\\u27B0\\u27BF\\u2B1B\\u2B1C\\u2B50\\u2B55]" +
        "|[\\u00A9\\u00AE\\u203C\\u2049\\u2122\\u2139\\u2194-\\u21AA\\u231A-\\u23FF\\u24C2\\u25AA-\\u25FE\\u2600-\\u27BF" +
        "\\u2934\\u2935\\u2B05-\\u2B07\\u3030\\u303D\\u3297\\u3299](?=\\uFE0F)" +
        "|\\uFE0F|\\u20E3|\\u200D|[\\x{1F000}-\\x{1FAFF}]"
)

private val EXTRA_SPACES = Regex("[ \\t]{2,}")

/** آیا متن ایموجی دارد؟ */
fun String.hasEmoji(): Boolean = isNotEmpty() && EMOJI_REGEX.containsMatchIn(this)

/**
 * متن را بدون ایموجی برمی‌گرداند. اگر ایموجی نداشته باشد، همان رشته‌ی اصلی بدون هیچ
 * تغییری برمی‌گردد؛ وگرنه فاصله‌های اضافه جمع و دو سر تراشیده می‌شود.
 */
fun String.stripEmoji(): String =
    if (!hasEmoji()) this else replace(EMOJI_REGEX, "").replace(EXTRA_SPACES, " ").trim()

private val GrayscaleFilter: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix().apply { setToSaturation(0f) }
)

/** هر چیزِ رنگی (مثل ایموجی) را خاکستری می‌کند — برای سبک سوئیسی */
fun Modifier.monochrome(): Modifier = this.drawWithContent {
    drawIntoCanvas { canvas ->
        val paint = Paint().apply { colorFilter = GrayscaleFilter }
        canvas.saveLayer(Rect(0f, 0f, size.width, size.height), paint)
        drawContent()
        canvas.restore()
    }
}

/** رنگ متنِ خوانا روی یک زمینه: مشکی روی زمینه‌های روشن، سفید روی تیره */
fun readableOn(background: Color, dark: Color = Color(0xFF111111), light: Color = Color.White): Color =
    if (background.luminance() > 0.55f) dark else light
