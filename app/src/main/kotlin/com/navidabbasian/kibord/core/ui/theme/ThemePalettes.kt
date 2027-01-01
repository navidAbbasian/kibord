package com.navidabbasian.kibord.core.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * پالت دو سبک «رترو» و «پاتوق». هر سبک هم حالت روشن دارد هم تیره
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
    /** رنگ سایه‌ی سخت؛ پیش‌فرض همان [ink] */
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

private val patoghAccents = listOf(
    Color(0xFFBD482C), Color(0xFFC36825), Color(0xFFAC7905), Color(0xFF62832F),
    Color(0xFF118479), Color(0xFF3676AD), Color(0xFF8456AF), Color(0xFFB63D76),
)

val PatoghLight = KiPalette(
    dark = false,
    background = Color(0xFFFFF9EE), surface = Color.White, surfaceHigh = Color(0xFFFFEADC),
    text = Color(0xFF183343), textSoft = Color(0xFF536674), ink = Color(0xFF183343),
    primary = Color(0xFFAA3816), onPrimary = Color.White,
    secondary = Color(0xFFFFDD92), onSecondary = Color(0xFF483010),
    tertiary = Color(0xFF11645F), onTertiary = Color.White,
    success = Color(0xFF13745C), warning = Color(0xFFAE6504),
    danger = Color(0xFFB42D40), onDanger = Color.White, gold = Color(0xFFFFBC44),
    teamColors = listOf(
        Color(0xFFD0431E), Color(0xFFFFC45B), Color(0xFF53CDA9), Color(0xFF714B9B),
        Color(0xFFA8BD4B), Color(0xFFFF9763), Color(0xFF2C699D), Color(0xFFF690AB),
    ),
    accents = patoghAccents,
)

val PatoghDark = PatoghLight.copy(
    dark = true,
    background = Color(0xFF14242E), surface = Color(0xFF233947), surfaceHigh = Color(0xFF57392F),
    text = Color(0xFFFFF7E6), textSoft = Color(0xFFBDCBD3), ink = Color(0xFFFFF7E6),
    primary = Color(0xFFFFB89A), onPrimary = Color(0xFF492B20),
    tertiary = Color(0xFF74DECB), onTertiary = Color(0xFF0B403B),
    success = Color(0xFF68E1BB), warning = Color(0xFFFFCA74),
    danger = Color(0xFFFF9DA7), onDanger = Color(0xFF5D1021),
)

/** پالتِ یک سبک در حالت روشن/تیره — برای سبک‌های «پوسته‌دار» (رترو، پاتوق) */
val ClayLight = PatoghLight.copy(
    background=Color(0xFFFFEFDA), surface=Color(0xFFFFF8EB), surfaceHigh=Color(0xFFF3D9BA),
    text=Color(0xFF143643), textSoft=Color(0xFF70452F), ink=Color(0xFF77401F),
    shadow=Color(0x663B1A08), primary=Color(0xFF086257), onPrimary=Color.White,
    secondary=Color(0xFFB3430D), onSecondary=Color.White)
val ClayDark = PatoghDark.copy(
    background=Color(0xFF172F32), surface=Color(0xFF254240), surfaceHigh=Color(0xFF34514C),
    text=Color(0xFFFFF4E2), textSoft=Color(0xFFF5D8B8), ink=Color(0xFFEDB474),
    shadow=Color(0x99061111), primary=Color(0xFFFFBB6C), onPrimary=Color(0xFF302014))
val ComicLight = RetroLight.copy(
    background=Color(0xFFFFF2D1), surface=Color(0xFFFFF9E8), surfaceHigh=Color(0xFFFFDE77),
    text=Color(0xFF06192D), textSoft=Color(0xFF324158), ink=Color(0xFF041529),
    shadow=Color(0xFF041529), primary=Color(0xFF07578B), onPrimary=Color.White,
    secondary=Color(0xFFC01737), onSecondary=Color.White)
val ComicDark = RetroDark.copy(
    background=Color(0xFF061A35), surface=Color(0xFF0B2B4D), surfaceHigh=Color(0xFF163E65),
    text=Color(0xFFFFF4DC), textSoft=Color(0xFFC8E5FF), ink=Color(0xFFFFDA5C),
    shadow=Color(0xFF020816), primary=Color(0xFFFFCA16), onPrimary=Color(0xFF06192D),
    secondary=Color(0xFF56D6F4), onSecondary=Color(0xFF051E32))

fun paletteFor(style: KiStyle, dark: Boolean): KiPalette? = when (style) {
    KiStyle.CLAY -> if (dark) ClayDark else ClayLight
    KiStyle.COMIC -> if (dark) ComicDark else ComicLight
    KiStyle.RETRO -> if (dark) RetroDark else RetroLight
    KiStyle.PATOGH -> if (dark) PatoghDark else PatoghLight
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
