package com.navidabbasian.kibord.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Shapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * توکن‌های تکمیلی خارج از Material3:
 * شیشه‌گرایی، رنگ‌های معنایی و پالت تیم‌ها — همگی تم‌آگاه.
 */
@Immutable
data class KiBordExtras(
    val isDark: Boolean,
    val glass: Color,
    val glassStrong: Color,
    val glassBorder: Color,
    val glassBorderStrong: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val gold: Color,
    val teamColors: List<Color>,
    /** سبک سوئیسی فعال است؟ (سطوح تخت، بدون جلوه‌ی شیشه‌ای) */
    val swiss: Boolean = false,
    /** رنگ سایه‌ی سخت در سبک‌های پوسته‌دار؛ نامشخص یعنی همان رنگ قاب */
    val hardShadow: Color = Color.Unspecified,
)

private val DarkExtras = KiBordExtras(
    isDark = true,
    glass = Color(0x1AFFFFFF),
    glassStrong = Color(0x2EFFFFFF),
    glassBorder = Color(0x38FFFFFF),
    glassBorderStrong = Color(0x55FFFFFF),
    success = SuccessGreen,
    warning = WarningAmber,
    danger = DangerRed,
    gold = GoldAccent,
    teamColors = teamColorsOnDark,
)

private val LightExtras = KiBordExtras(
    isDark = false,
    glass = Color(0xB3FFFFFF),
    glassStrong = Color(0xE6FFFFFF),
    glassBorder = Color(0x1A4A3A78),
    glassBorderStrong = Color(0x334A3A78),
    success = SuccessGreenDeep,
    warning = WarningAmberDeep,
    danger = DangerRedDeep,
    gold = Color(0xFFDFA943),
    teamColors = teamColorsOnLight,
)

// ---- سوئیسی: سطوح تخت و مات؛ «شیشه» همان خاکستریِ تخت است و مرز، خط مویی ----
private val SwissLightExtras = KiBordExtras(
    isDark = false,
    glass = SwissPaperDim,
    glassStrong = SwissPaper,
    glassBorder = Color(0x26111111),
    glassBorderStrong = SwissInk,
    success = Color(0xFF1C9A62),
    warning = Color(0xFFE5A400),
    danger = SwissRedDeep,
    gold = SwissInk,
    teamColors = teamColorsSwissLight,
    swiss = true,
)

private val SwissDarkExtras = KiBordExtras(
    isDark = true,
    glass = SwissNightRaised,
    glassStrong = SwissNightHigh,
    glassBorder = Color(0x33FFFFFF),
    glassBorderStrong = Color(0xFFF5F5F3),
    success = Color(0xFF34C985),
    warning = Color(0xFFFFC21F),
    danger = Color(0xFFFF6B5E),
    gold = Color(0xFFF5F5F3),
    teamColors = teamColorsSwissDark,
    swiss = true,
)

// ---- سبک‌های پوسته‌دار (رترو، پیکسلی، گرافیتی): همه از یک [KiPalette] ساخته می‌شوند ----
// «شیشه» همان سطحِ مات است و قابِ قوی همان «جوهر» تا کارت‌ها قابِ ضخیم و واضح بگیرند
private fun skinnedExtras(p: KiPalette) = KiBordExtras(
    isDark = p.dark,
    glass = p.surface,
    glassStrong = p.surfaceHigh,
    glassBorder = p.ink.copy(alpha = 0.55f),
    glassBorderStrong = p.ink,
    success = p.success,
    warning = p.warning,
    danger = p.danger,
    gold = p.gold,
    teamColors = p.teamColors,
    hardShadow = p.shadow,
)

private fun skinnedScheme(p: KiPalette): ColorScheme {
    val base = if (p.dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = p.primary,
        onPrimary = p.onPrimary,
        primaryContainer = p.surfaceHigh,
        onPrimaryContainer = p.text,
        secondary = p.secondary,
        onSecondary = p.onSecondary,
        tertiary = p.tertiary,
        onTertiary = p.onTertiary,
        background = p.background,
        onBackground = p.text,
        surface = p.surface,
        onSurface = p.text,
        surfaceVariant = p.surfaceHigh,
        onSurfaceVariant = p.textSoft,
        error = p.danger,
        onError = p.onDanger,
        outline = p.ink,
    )
}

/**
 * ظرف‌های متریال (دیالوگ، منو، ...) با گوشه‌ی سبک فعال. متریال فقط شکل‌های گوشه‌ای
 * می‌پذیرد، پس «پیکسلی» این‌جا با گوشه‌ی بریده (نزدیک‌ترین فرم) نشان داده می‌شود.
 */
private fun skinnedShapes(): Shapes {
    val skin = KiStyleHolder.skin
    fun c(r: Int): CornerBasedShape = when (skin.shapeKind) {
        KiShapeKind.ROUND -> RoundedCornerShape((r * skin.radiusScale).dp)
        KiShapeKind.SQUARE -> RoundedCornerShape(0.dp)
        KiShapeKind.PIXEL -> CutCornerShape((r / 3).coerceAtLeast(3).dp)
        KiShapeKind.CUT -> CutCornerShape((r * skin.radiusScale).dp)
    }
    return Shapes(extraSmall = c(6), small = c(12), medium = c(16), large = c(24), extraLarge = c(32))
}

private fun skinnedTypography(style: KiStyle): Typography = when (style) {
    KiStyle.GRAFFITI -> KiBordTypography.copy(
        displayLarge = KiBordTypography.displayLarge.copy(fontWeight = FontWeight.Black),
        displayMedium = KiBordTypography.displayMedium.copy(fontWeight = FontWeight.Black),
        headlineLarge = KiBordTypography.headlineLarge.copy(fontWeight = FontWeight.Black),
        headlineMedium = KiBordTypography.headlineMedium.copy(fontWeight = FontWeight.Black),
        titleLarge = KiBordTypography.titleLarge.copy(fontWeight = FontWeight.Black),
        titleMedium = KiBordTypography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
        labelLarge = KiBordTypography.labelLarge.copy(fontWeight = FontWeight.Black),
    )
    KiStyle.RETRO -> KiBordTypography.copy(
        displayLarge = KiBordTypography.displayLarge.copy(fontWeight = FontWeight.Black),
        displayMedium = KiBordTypography.displayMedium.copy(fontWeight = FontWeight.Black),
        headlineLarge = KiBordTypography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
        headlineMedium = KiBordTypography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
        titleLarge = KiBordTypography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
        titleMedium = KiBordTypography.titleMedium.copy(fontWeight = FontWeight.Bold),
        labelLarge = KiBordTypography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
    )
    else -> KiBordTypography.copy(
        // پیکسلی: وزن یکدست و سنگین، مثل متن کنسول‌های قدیمی
        displayLarge = KiBordTypography.displayLarge.copy(fontWeight = FontWeight.ExtraBold),
        displayMedium = KiBordTypography.displayMedium.copy(fontWeight = FontWeight.ExtraBold),
        headlineLarge = KiBordTypography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
        headlineMedium = KiBordTypography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
        titleLarge = KiBordTypography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
        titleMedium = KiBordTypography.titleMedium.copy(fontWeight = FontWeight.Bold),
        labelLarge = KiBordTypography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
    )
}

val LocalKiBordExtras = staticCompositionLocalOf { DarkExtras }

/** رنگ اکسنت بازی فعال — هاب بنفش برند، هر بازی رنگ خودش را فراهم می‌کند */
val LocalGameAccent = staticCompositionLocalOf { VioletPrimary }

private val DarkScheme = darkColorScheme(
    primary = VioletPrimary,
    onPrimary = Color(0xFF2A1E52),
    primaryContainer = VioletDeep,
    onPrimaryContainer = Color(0xFFF1EBFF),
    secondary = WarningAmber,
    onSecondary = Color(0xFF473308),
    tertiary = SuccessGreen,
    onTertiary = Color(0xFF0A3D28),
    background = DarkBackground,
    onBackground = Color(0xFFF5F1FB),
    surface = DarkSurface,
    onSurface = Color(0xFFF5F1FB),
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = Color(0xFFC4BAD8),
    error = DangerRed,
    onError = Color(0xFF4E1B1B),
    outline = Color(0xFF5D5377),
)

private val LightScheme = lightColorScheme(
    primary = VioletDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE5FF),
    onPrimaryContainer = Color(0xFF3A2B6B),
    secondary = WarningAmberDeep,
    onSecondary = Color.White,
    tertiary = SuccessGreenDeep,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = Color(0xFF2B2438),
    surface = LightSurface,
    onSurface = Color(0xFF2B2438),
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = Color(0xFF6A6180),
    error = DangerRedDeep,
    onError = Color.White,
    outline = Color(0xFFCFC5E2),
)

private val SwissLightScheme = lightColorScheme(
    primary = SwissRed,
    onPrimary = Color.White,
    primaryContainer = SwissPaperDim,
    onPrimaryContainer = SwissInk,
    secondary = SwissInk,
    onSecondary = Color.White,
    tertiary = Color(0xFF1C9A62),
    onTertiary = Color.White,
    background = SwissPaper,
    onBackground = SwissInk,
    surface = SwissPaper,
    onSurface = SwissInk,
    surfaceVariant = SwissPaperDim,
    onSurfaceVariant = SwissGrey,
    error = SwissRedDeep,
    onError = Color.White,
    outline = SwissStone,
)

private val SwissDarkScheme = darkColorScheme(
    primary = SwissRedBright,
    onPrimary = Color.White,
    primaryContainer = SwissNightHigh,
    onPrimaryContainer = Color(0xFFF5F5F3),
    secondary = Color(0xFFF5F5F3),
    onSecondary = SwissInk,
    tertiary = Color(0xFF34C985),
    onTertiary = SwissInk,
    background = SwissNight,
    onBackground = Color(0xFFF5F5F3),
    surface = SwissNightRaised,
    onSurface = Color(0xFFF5F5F3),
    surfaceVariant = SwissNightHigh,
    onSurfaceVariant = Color(0xFFA3A3A0),
    error = Color(0xFFFF6B5E),
    onError = SwissInk,
    outline = Color(0xFF3A3A3A),
)

/** در سبک سوئیسی هیچ ظرفی گرد نیست: دیالوگ، کارت، منو و ... همه تیز */
private val SwissShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(0.dp),
    medium = RoundedCornerShape(0.dp),
    large = RoundedCornerShape(0.dp),
    extraLarge = RoundedCornerShape(0.dp),
)

@Composable
fun KiBordTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    style: KiStyle = KiStyle.Default,
    content: @Composable () -> Unit
) {
    // پیش از ساخته‌شدن فرزندان، سبک غیرکامپوزی هم هم‌گام می‌شود ([kiShape] و مشابه)
    KiStyleHolder.current = style
    val swiss = style == KiStyle.SWISS
    val palette = paletteFor(style, darkTheme)
    val extras = when {
        palette != null -> skinnedExtras(palette)
        swiss && darkTheme -> SwissDarkExtras
        swiss -> SwissLightExtras
        darkTheme -> DarkExtras
        else -> LightExtras
    }
    val scheme = when {
        palette != null -> skinnedScheme(palette)
        swiss && darkTheme -> SwissDarkScheme
        swiss -> SwissLightScheme
        darkTheme -> DarkScheme
        else -> LightScheme
    }
    CompositionLocalProvider(
        LocalKiStyle provides style,
        LocalKiBordExtras provides extras,
        // اکسنت پیش‌فرضِ هاب و صفحه‌های بدون بازی؛ بازی‌ها در KiBordApp اکسنت خودشان را می‌دهند
        LocalGameAccent provides when {
            palette != null -> palette.accents[0]
            !swiss -> VioletPrimary
            darkTheme -> SwissRedBright
            else -> SwissRed
        },
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = when {
                palette != null -> skinnedTypography(style)
                swiss -> SwissTypography
                else -> KiBordTypography
            },
            shapes = when {
                palette != null -> skinnedShapes()
                swiss -> SwissShapes
                else -> Shapes()
            },
            content = content
        )
    }
}

/** پالتِ فعال برای سبک‌های پوسته‌دار؛ برای سوئیسی و کلاسیک تهی */
@Composable
fun currentPalette(): KiPalette? = paletteFor(LocalKiStyle.current, LocalKiBordExtras.current.isDark)

/**
 * رنگ اکسنت مؤثر: در سبک سوئیسی همه‌ی بازی‌ها یک قرمزِ برند دارند
 * (قرمز روشن‌تر در حالت تیره)، در سبک‌های پوسته‌دار اکسنت بازی به پالتِ سبک نگاشت می‌شود،
 * و در کلاسیک رنگ اختصاصیِ هر بازی.
 */
@Composable
fun gameAccentFor(classicAccent: Color): Color {
    currentPalette()?.let { return it.accentFor(classicAccent) }
    if (LocalKiStyle.current != KiStyle.SWISS) return classicAccent
    return if (LocalKiBordExtras.current.isDark) SwissRedBright else SwissRed
}

/** رنگ سایه‌ی سخت: رنگ اختصاصی سبک، وگرنه همان رنگ قاب */
val KiBordExtras.shadowColor: Color
    get() = if (hardShadow == Color.Unspecified) glassBorderStrong else hardShadow

/** دسترسی کوتاه به توکن‌های تکمیلی تم */
val kiExtras: KiBordExtras
    @Composable get() = LocalKiBordExtras.current

/** رنگ برندِ اپ برای عناصر هاب: بنفشِ برند در کلاسیک، قرمز در سوئیسی، رنگ اصلی پالت در سبک‌های پوسته‌دار */
val brandAccent: Color
    @Composable get() = currentPalette()?.accents?.get(0) ?: gameAccentFor(VioletPrimary)

/** نسخه‌ی عمیق‌ترِ [brandAccent] برای انتهای گرادیان‌ها و متن روی زمینه‌ی روشن */
val brandAccentDeep: Color
    @Composable get() = currentPalette()?.let { lerp(it.accents[0], it.ink, if (it.dark) 0.0f else 0.25f) }
        ?: if (LocalKiStyle.current == KiStyle.SWISS) SwissRedDeep else VioletDeep

/** رنگ‌های مرحله‌ایِ کلمز و مشابه: آبی و بنفش پاستلی در کلاسیک، کبالت و مشکیِ تخت در سوئیسی، از پالت در سبک‌های پوسته‌دار */
val accentBlue: Color
    @Composable get() = currentPalette()?.accents?.get(5)
        ?: if (LocalKiStyle.current == KiStyle.SWISS) Color(0xFF1E50D6) else Color(0xFF64B5F6)

val accentPurple: Color
    @Composable get() = currentPalette()?.accents?.get(6)
        ?: if (LocalKiStyle.current == KiStyle.SWISS) MaterialTheme.colorScheme.onBackground else Color(0xFFBA68C8)
