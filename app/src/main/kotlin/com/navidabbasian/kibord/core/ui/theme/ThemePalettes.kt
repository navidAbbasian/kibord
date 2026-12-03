package com.navidabbasian.kibord.core.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * پالت سه سبک «رترو»، «پیکسلی» و «گرافیتی». هر سبک هم حالت روشن دارد هم تیره
 * (تیره/روشن جدا از سبک انتخاب می‌شود). «جوهر» ([KiPalette.ink]) رنگ قاب و سایه‌ی سخت است.
 *
 * قاعده‌ی خوانایی (با تست [com.navidabbasian.kibord.core.ui.ThemeContrastTest] قفل شده):
 * متن روی زمینه/سطح ≥ ۴٫۵ و متن روی اکسنت‌ها ≥ ۳ (دکمه‌ها متن درشت‌اند).
 */
data class KiPalette(
    val dark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val text: Color,
    val textSoft: Color,
    val ink: Color,
    /** رنگ سایه‌ی سخت؛ پیش‌فرض همان [ink] (گرافیتی قابِ روشن با سایه‌ی سیاه دارد) */
    val shadow: Color = ink,
    val primary: Color,
    val onPrimary: Color,
    val secondary: Color,
    val onSecondary: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val onDanger: Color,
    val gold: Color,
    val teamColors: List<Color>,
    /** اکسنت‌هایی که اکسنت کلاسیکِ هر بازی به نزدیک‌ترین رنگیِ آن‌ها نگاشت می‌شود */
    val accents: List<Color>,
)

// ======================= رترو: دهه‌ی ۷۰ — کاغذ کرم، قهوه‌ای، نارنجی سوخته، خردلی، سبزآبی =======================
val RetroLight = KiPalette(
    dark = false,
    background = Color(0xFFF3E6CC),
    surface = Color(0xFFFFF4DC),
    surfaceHigh = Color(0xFFEBD9B4),
    text = Color(0xFF3A2619),
    textSoft = Color(0xFF6B4E3C),
    ink = Color(0xFF3A2619),
    primary = Color(0xFFC13B14),
    onPrimary = Color(0xFFFFF4DC),
    secondary = Color(0xFFE9A820),
    onSecondary = Color(0xFF3A2619),
    tertiary = Color(0xFF177268),
    onTertiary = Color(0xFFFFF4DC),
    success = Color(0xFF2F8F5B),
    warning = Color(0xFFE9A820),
    danger = Color(0xFFB3261E),
    onDanger = Color(0xFFFFF4DC),
    gold = Color(0xFFE9A820),
    teamColors = listOf(
        Color(0xFFC13B14), Color(0xFFE9A820), Color(0xFF1B7F74), Color(0xFF7B4B94),
        Color(0xFF6E8B2E), Color(0xFFB0562C), Color(0xFF2F6F9F), Color(0xFFD1708F),
    ),
    accents = listOf(
        Color(0xFFC13B14), Color(0xFFC8701F), Color(0xFFB98300), Color(0xFF6E8B2E),
        Color(0xFF1B7F74), Color(0xFF2F6F9F), Color(0xFF7B4B94), Color(0xFFB04A6E),
    ),
)

val RetroDark = KiPalette(
    dark = true,
    background = Color(0xFF2A1B14),
    surface = Color(0xFF3A271D),
    surfaceHigh = Color(0xFF4A3426),
    text = Color(0xFFF6E7C8),
    textSoft = Color(0xFFD2BB96),
    ink = Color(0xFFF6E7C8),
    primary = Color(0xFFF2703F),
    onPrimary = Color(0xFF2A1B14),
    secondary = Color(0xFFF3BB3D),
    onSecondary = Color(0xFF2A1B14),
    tertiary = Color(0xFF3FBFAE),
    onTertiary = Color(0xFF2A1B14),
    success = Color(0xFF5ED08F),
    warning = Color(0xFFF3BB3D),
    danger = Color(0xFFFF7A68),
    onDanger = Color(0xFF2A1B14),
    gold = Color(0xFFF3BB3D),
    teamColors = listOf(
        Color(0xFFF2703F), Color(0xFFF3BB3D), Color(0xFF3FBFAE), Color(0xFFB98AD6),
        Color(0xFFA6C257), Color(0xFFE08B5C), Color(0xFF6FA8D8), Color(0xFFEC95B0),
    ),
    accents = listOf(
        Color(0xFFE2582B), Color(0xFFC8701F), Color(0xFFB98300), Color(0xFF6E8B2E),
        Color(0xFF1F9C8E), Color(0xFF3F82C0), Color(0xFF8E62B0), Color(0xFFC45A80),
    ),
)

// ======================= پیکسلی: پالت ۱۶رنگیِ کنسول‌های ۸ بیتی — نیمه‌شب، قرمز، زرد، سبز لیزری =======================
val PixelDark = KiPalette(
    dark = true,
    background = Color(0xFF12122A),
    surface = Color(0xFF1D1F45),
    surfaceHigh = Color(0xFF2A2D63),
    text = Color(0xFFFFF1E8),
    textSoft = Color(0xFFC2C3E0),
    ink = Color(0xFFFFF1E8),
    primary = Color(0xFFFF2E6A),
    onPrimary = Color(0xFF12122A),
    secondary = Color(0xFFFFEC27),
    onSecondary = Color(0xFF12122A),
    tertiary = Color(0xFF00E436),
    onTertiary = Color(0xFF12122A),
    success = Color(0xFF00E436),
    warning = Color(0xFFFFA300),
    danger = Color(0xFFFF4D4D),
    onDanger = Color(0xFF12122A),
    gold = Color(0xFFFFEC27),
    teamColors = listOf(
        Color(0xFFFF2E6A), Color(0xFF29ADFF), Color(0xFF00E436), Color(0xFFFFEC27),
        Color(0xFFFF77A8), Color(0xFFFFA300), Color(0xFF83769C), Color(0xFFFFCCAA),
    ),
    accents = listOf(
        Color(0xFFE8003F), Color(0xFFE07000), Color(0xFFB88A00), Color(0xFF00A844),
        Color(0xFF0097B2), Color(0xFF3A6FD8), Color(0xFF7B5FD6), Color(0xFFE0457F),
    ),
)

val PixelLight = KiPalette(
    dark = false,
    background = Color(0xFFE8E6C8),
    surface = Color(0xFFF7F5DC),
    surfaceHigh = Color(0xFFD8D5B0),
    text = Color(0xFF1D2B53),
    textSoft = Color(0xFF4B5788),
    ink = Color(0xFF1D2B53),
    primary = Color(0xFFD1003C),
    onPrimary = Color(0xFFF7F5DC),
    secondary = Color(0xFFFFC800),
    onSecondary = Color(0xFF1D2B53),
    tertiary = Color(0xFF007A3D),
    onTertiary = Color(0xFFF7F5DC),
    success = Color(0xFF007A3D),
    warning = Color(0xFFE08A00),
    danger = Color(0xFFC02020),
    onDanger = Color(0xFFF7F5DC),
    gold = Color(0xFFFFC800),
    teamColors = listOf(
        Color(0xFFD1003C), Color(0xFF1A73C8), Color(0xFF007A3D), Color(0xFFE0A800),
        Color(0xFFD1558A), Color(0xFFE08A00), Color(0xFF65589A), Color(0xFFAB5236),
    ),
    accents = listOf(
        Color(0xFFD1003C), Color(0xFFC76B00), Color(0xFFB88A00), Color(0xFF007A3D),
        Color(0xFF007A8F), Color(0xFF1A73C8), Color(0xFF65589A), Color(0xFFC8407A),
    ),
)

// ======================= گرافیتی: آسفالت، دیوار بتنی و اسپری نئونی =======================
val GraffitiDark = KiPalette(
    dark = true,
    background = Color(0xFF121218),
    surface = Color(0xFF1D1D28),
    surfaceHigh = Color(0xFF2A2A3A),
    text = Color(0xFFF4F4F0),
    textSoft = Color(0xFFB9B9C8),
    ink = Color(0xFFF4F4F0),
    shadow = Color(0xFF000000),
    primary = Color(0xFFFF2E93),
    onPrimary = Color(0xFF0B0B10),
    secondary = Color(0xFFC6FF00),
    onSecondary = Color(0xFF0B0B10),
    tertiary = Color(0xFF00E5FF),
    onTertiary = Color(0xFF0B0B10),
    success = Color(0xFF3DFF8A),
    warning = Color(0xFFFFE600),
    danger = Color(0xFFFF5A36),
    onDanger = Color(0xFF0B0B10),
    gold = Color(0xFFFFE600),
    teamColors = listOf(
        Color(0xFFFF2E93), Color(0xFFC6FF00), Color(0xFF00E5FF), Color(0xFFFFE600),
        Color(0xFFFF6B1A), Color(0xFF9D6BFF), Color(0xFF3DFF8A), Color(0xFFFF8FC8),
    ),
    accents = listOf(
        Color(0xFFE8228A), Color(0xFFE8590C), Color(0xFFB88A00), Color(0xFF3FA000),
        Color(0xFF0097B2), Color(0xFF3D7BFF), Color(0xFF8B5CFF), Color(0xFFD94F9A),
    ),
)

val GraffitiLight = KiPalette(
    dark = false,
    background = Color(0xFFE6E3DA),
    surface = Color(0xFFF6F4EE),
    surfaceHigh = Color(0xFFD6D2C6),
    text = Color(0xFF111114),
    textSoft = Color(0xFF4B4B58),
    ink = Color(0xFF111114),
    primary = Color(0xFFD6006F),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFFC6FF00),
    onSecondary = Color(0xFF111114),
    tertiary = Color(0xFF007E92),
    onTertiary = Color(0xFFFFFFFF),
    success = Color(0xFF008F46),
    warning = Color(0xFFFFD400),
    danger = Color(0xFFC62A0B),
    onDanger = Color(0xFFFFFFFF),
    gold = Color(0xFFFFD400),
    teamColors = listOf(
        Color(0xFFD6006F), Color(0xFF8FBF00), Color(0xFF007E92), Color(0xFFE6B800),
        Color(0xFFE05A00), Color(0xFF7A3FE0), Color(0xFF008F46), Color(0xFFE0579F),
    ),
    accents = listOf(
        Color(0xFFD6006F), Color(0xFFE05A00), Color(0xFFB88A00), Color(0xFF3F8F00),
        Color(0xFF007E92), Color(0xFF1A5FD0), Color(0xFF7A3FE0), Color(0xFFE0579F),
    ),
)

/** پالتِ یک سبک در حالت روشن/تیره — برای سبک‌های «پوسته‌دار» (رترو، پیکسلی، گرافیتی) */
fun paletteFor(style: KiStyle, dark: Boolean): KiPalette? = when (style) {
    KiStyle.RETRO -> if (dark) RetroDark else RetroLight
    KiStyle.PIXEL -> if (dark) PixelDark else PixelLight
    KiStyle.GRAFFITI -> if (dark) GraffitiDark else GraffitiLight
    else -> null
}

/** نسبت کنتراست WCAG بین دو رنگ (۱ تا ۲۱) */
fun contrastRatio(a: Color, b: Color): Float {
    val la = luminanceOf(a)
    val lb = luminanceOf(b)
    val hi = maxOf(la, lb)
    val lo = minOf(la, lb)
    return (hi + 0.05f) / (lo + 0.05f)
}

private fun luminanceOf(c: Color): Float {
    fun lin(v: Float): Float = if (v <= 0.03928f) v / 12.92f else Math.pow(((v + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
    return 0.2126f * lin(c.red) + 0.7152f * lin(c.green) + 0.0722f * lin(c.blue)
}

/** از بین دو رنگِ متن، آن‌که روی [background] کنتراست بیشتری دارد */
fun bestContent(background: Color, a: Color = Color(0xFF111111), b: Color = Color.White): Color =
    if (contrastRatio(background, a) >= contrastRatio(background, b)) a else b

/** رنگ‌مایه‌ی (Hue) یک رنگ از ۰ تا ۳۶۰؛ برای رنگ‌های بی‌رنگ (خاکستری) صفر */
internal fun hueOf(c: Color): Float {
    val r = c.red; val g = c.green; val b = c.blue
    val max = maxOf(r, g, b); val min = minOf(r, g, b)
    val d = max - min
    if (d < 1e-4f) return 0f
    val h = when (max) {
        r -> ((g - b) / d) % 6f
        g -> (b - r) / d + 2f
        else -> (r - g) / d + 4f
    } * 60f
    return if (h < 0f) h + 360f else h
}

/**
 * اکسنتِ هر بازی در این پالت: اکسنت کلاسیکِ بازی به نزدیک‌ترین رنگ‌مایه در
 * [KiPalette.accents] نگاشت می‌شود؛ پس بازی‌ها همچنان رنگ‌های متفاوت دارند ولی
 * همه از پالتِ سبک بیرون نمی‌روند.
 */
fun KiPalette.accentFor(classic: Color): Color {
    val h = hueOf(classic)
    // اکسنت‌ها به ترتیب رنگ‌مایه‌اند: قرمز→نارنجی→زرد→سبز→فیروزه‌ای→آبی→بنفش→صورتی
    val index = ((h / 360f) * accents.size + 0.5f).toInt() % accents.size
    return accents[index]
}
