package com.navidabbasian.kibord.core.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * آیکون‌های خطیِ سبک سوئیسی (شبکه‌ی ۴۸×۴۸، خط ۳، سرِ گرد): جایگزین ایموجی در رابط.
 * این فهرست با پیش‌نمایش art/brand/icons.html هم‌خوان است.
 */
object KiIcons {

    private fun line(name: String, path: String): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 48.dp,
            defaultHeight = 48.dp,
            viewportWidth = 48f,
            viewportHeight = 48f,
        ).addPath(
            pathData = PathParser().parsePathString(path).toNodes(),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 3f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()

    val Bubble: ImageVector by lazy { line("Bubble", "M8 10h32a4 4 0 0 1 4 4v14a4 4 0 0 1-4 4H22l-8 8v-8H8a4 4 0 0 1-4-4V14a4 4 0 0 1 4-4zM14 19h20M14 25h12") }
    val Bomb: ImageVector by lazy { line("Bomb", "M7 29a14 14 0 1 0 28 0a14 14 0 1 0 -28 0M31 19l6-6M37 13l3-5M39 15l6-1M36 10l-1-6") }
    val Mask: ImageVector by lazy { line("Mask", "M6 11c12-4 24-4 36 0 0 18-6 30-18 30S6 29 6 11zM13 21a3 3 0 1 0 6 0a3 3 0 1 0 -6 0M29 21a3 3 0 1 0 6 0a3 3 0 1 0 -6 0M16 30q8 6 16 0") }
    val Pen: ImageVector by lazy { line("Pen", "M24 4l12 18-12 22-12-22zM24 22v22M21.5 22a2.5 2.5 0 1 0 5.0 0a2.5 2.5 0 1 0 -5.0 0") }
    val Sheet: ImageVector by lazy { line("Sheet", "M12 5h18l9 9v29H12zM30 5v9h9M18 24h14M18 31h14M18 38h8") }
    val Mime: ImageVector by lazy { line("Mime", "M19 10a5 5 0 1 0 10 0a5 5 0 1 0 -10 0M24 16v15M24 21l-11 6M24 21l11-9M24 31l-8 12M24 31l8 12") }
    val MimeDuo: ImageVector by lazy { line("MimeDuo", "M10.5 12a4.5 4.5 0 1 0 9.0 0a4.5 4.5 0 1 0 -9.0 0M15 17v12M15 21l-8 5M15 21l8-4M15 29l-5 11M15 29l5 11M28.5 12a4.5 4.5 0 1 0 9.0 0a4.5 4.5 0 1 0 -9.0 0M33 17v12M33 21l-8-4M33 21l8 5M33 29l-5 11M33 29l5 11") }
    val Sound: ImageVector by lazy { line("Sound", "M6 19h8l11-9v28l-11-9H6zM32 18q5 6 0 12M37 13q9 11 0 22") }
    val Taboo: ImageVector by lazy { line("Taboo", "M7 24a17 17 0 1 0 34 0a17 17 0 1 0 -34 0M12 36L36 12") }
    val Spy: ImageVector by lazy { line("Spy", "M8 20a12 12 0 1 0 24 0a12 12 0 1 0 -24 0M29 29l13 13") }
    val Forehead: ImageVector by lazy { line("Forehead", "M13 5h22a3 3 0 0 1 3 3v10a3 3 0 0 1 -3 3h-22a3 3 0 0 1 -3 -3v-10a3 3 0 0 1 3 -3zM14 32a10 10 0 1 0 20 0a10 10 0 1 0 -20 0M20 31v0M28 31v0M20 37q4 3 8 0") }
    val Key: ImageVector by lazy { line("Key", "M7 24a8 8 0 1 0 16 0a8 8 0 1 0 -16 0M23 24h21M38 24v8M31 24v6") }
    val Proverb: ImageVector by lazy { line("Proverb", "M10 6h28v31l-4 4-4-4-4 4-4-4-4 4-4-4-4 4zM16 15h16M16 22h16M16 29h8") }
    val Hat: ImageVector by lazy { line("Hat", "M6 22h36M12 22l3-12h18l3 12M10 34a6 6 0 1 0 12 0a6 6 0 1 0 -12 0M26 34a6 6 0 1 0 12 0a6 6 0 1 0 -12 0M22 34h4") }
    val Moon: ImageVector by lazy { line("Moon", "M30 6a18 18 0 1 0 12 30A15 15 0 0 1 30 6z") }
    val Who: ImageVector by lazy { line("Who", "M17 18c0-6 4-9 8-9s8 3 8 8c0 6-8 7-8 14M23.8 40a1.2 1.2 0 1 0 2.4 0a1.2 1.2 0 1 0 -2.4 0") }
    val Backgammon: ImageVector by lazy { line("Backgammon", "M4 42l6-32 6 32zM18 42l6-32 6 32zM32 42l6-32 6 32z") }
    val Ludo: ImageVector by lazy { line("Ludo", "M18 12a6 6 0 1 0 12 0a6 6 0 1 0 -12 0M18 43c0-11 3-16 6-18 3 2 6 7 6 18zM14 43h20") }
    val Dooz: ImageVector by lazy { line("Dooz", "M18 6v36M30 6v36M6 18h36M6 30h36") }
    val Hokm: ImageVector by lazy { line("Hokm", "M13 5h22a3 3 0 0 1 3 3v32a3 3 0 0 1 -3 3h-22a3 3 0 0 1 -3 -3v-32a3 3 0 0 1 3 -3zM24 15l7 9-7 9-7-9z") }
    val Shelem: ImageVector by lazy { line("Shelem", "M7 37l3-21 9 10 5-15 5 15 9-10 3 21zM7 41h34") }
    val Uno: ImageVector by lazy { line("Uno", "M14 5h20a4 4 0 0 1 4 4v30a4 4 0 0 1 -4 4h-20a4 4 0 0 1 -4 -4v-30a4 4 0 0 1 4 -4zM24 14c7 0 11 6 9 13s-6 12-13 8-4-21 4-21z") }
    val Grid: ImageVector by lazy { line("Grid", "M10 6h7a4 4 0 0 1 4 4v7a4 4 0 0 1 -4 4h-7a4 4 0 0 1 -4 -4v-7a4 4 0 0 1 4 -4zM31 6h7a4 4 0 0 1 4 4v7a4 4 0 0 1 -4 4h-7a4 4 0 0 1 -4 -4v-7a4 4 0 0 1 4 -4zM10 27h7a4 4 0 0 1 4 4v7a4 4 0 0 1 -4 4h-7a4 4 0 0 1 -4 -4v-7a4 4 0 0 1 4 -4zM31 27h7a4 4 0 0 1 4 4v7a4 4 0 0 1 -4 4h-7a4 4 0 0 1 -4 -4v-7a4 4 0 0 1 4 -4z") }
    val Dice: ImageVector by lazy { line("Dice", "M14 6h20a8 8 0 0 1 8 8v20a8 8 0 0 1 -8 8h-20a8 8 0 0 1 -8 -8v-20a8 8 0 0 1 8 -8zM13.8 16a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0 -4.4 0M29.8 16a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0 -4.4 0M21.8 24a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0 -4.4 0M13.8 32a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0 -4.4 0M29.8 32a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0 -4.4 0") }
    val Home: ImageVector by lazy { line("Home", "M6 22L24 6l18 16v20H29V30H19v12H6z") }
    val Book: ImageVector by lazy { line("Book", "M5 10h16q3 0 3 3v28q-2-4-6-4H5zM43 10H27q-3 0-3 3v28q2-4 6-4h13z") }
    val Sliders: ImageVector by lazy { line("Sliders", "M6 14h36M6 24h36M6 34h36M12 14a4 4 0 1 0 8 0a4 4 0 1 0 -8 0M28 24a4 4 0 1 0 8 0a4 4 0 1 0 -8 0M16 34a4 4 0 1 0 8 0a4 4 0 1 0 -8 0") }
    val Back: ImageVector by lazy { line("Back", "M30 8L14 24l16 16") }
    val Check: ImageVector by lazy { line("Check", "M10 25l9 9 19-20") }
    val Close: ImageVector by lazy { line("Close", "M12 12l24 24M36 12L12 36") }
    val Plus: ImageVector by lazy { line("Plus", "M24 10v28M10 24h28") }
    val User: ImageVector by lazy { line("User", "M16 16a8 8 0 1 0 16 0a8 8 0 1 0 -16 0M8 42c0-9 7-14 16-14s16 5 16 14") }
    val Trophy: ImageVector by lazy { line("Trophy", "M14 6h20v14a10 10 0 0 1-20 0zM14 11H7v4a7 7 0 0 0 7 7M34 11h7v4a7 7 0 0 1-7 7M24 30v8M15 42h18") }
    val Info: ImageVector by lazy { line("Info", "M7 24a17 17 0 1 0 34 0a17 17 0 1 0 -34 0M24 22v12M24 15v0") }
    val Door: ImageVector by lazy { line("Door", "M12 42V8h24v34M6 42h36M29 25h.01") }
    val Globe: ImageVector by lazy { line("Globe", "M7 24a17 17 0 1 0 34 0a17 17 0 1 0 -34 0M7 24h34M24 7c-8 9-8 25 0 34M24 7c8 9 8 25 0 34") }
    val Target: ImageVector by lazy { line("Target", "M7 24a17 17 0 1 0 34 0a17 17 0 1 0 -34 0M14 24a10 10 0 1 0 20 0a10 10 0 1 0 -20 0M21 24a3 3 0 1 0 6 0a3 3 0 1 0 -6 0") }
    val Bolt: ImageVector by lazy { line("Bolt", "M27 4L10 27h12l-3 17 19-25H26z") }
    val Star: ImageVector by lazy { line("Star", "M24 5l5.6 11.4 12.4 1.8-9 8.8 2.1 12.4L24 33.5l-11.1 5.9L15 27l-9-8.8 12.4-1.8z") }

    /**
     * پیکتوگرامِ خطیِ معادل یک ایموجیِ تنها (برای سبک سوئیسی)؛ null یعنی معادلی نداریم
     * و ایموجی به‌صورت خاکستری نشان داده می‌شود.
     */
    fun forEmoji(emoji: String): ImageVector? = when (emoji.replace("\uFE0F", "").trim()) {
        "🏆", "🥇", "🥈", "🥉", "🏅", "🎖" -> Trophy
        "🎲", "🎰", "🃏" -> Dice
        "🚪" -> Door
        "🌐", "🌍" -> Globe
        "🎯" -> Target
        "👤", "🧑" -> User
        "⚡" -> Bolt
        "🌙" -> Moon
        "🔎", "🔍" -> Spy
        "🔑", "🗝" -> Key
        "💣" -> Bomb
        "🗣" -> Bubble
        "🎭" -> Mask
        "✍" -> Pen
        "📖", "📜" -> Book
        "⚙", "🎛" -> Sliders
        "🔊" -> Sound
        "🕵" -> Hat
        "⭐", "★" -> Star
        "👑" -> Shelem
        "✅", "✔" -> Check
        "❌" -> Close
        "ℹ" -> Info
        else -> null
    }

    /** آیکون هر بازی بر اساس شناسه‌ی کاتالوگ؛ null اگر آیکونی نداشته باشد */
    fun forGame(id: String): ImageVector? = when (id) {
        "kalamz" -> Bubble
        "dor" -> Bomb
        "gandegoo" -> Mask
        "esm_famil" -> Pen
        "esm_famil_sorati" -> Sheet
        "pantomime_classic" -> Mime
        "pantomime_rival" -> MimeDuo
        "sedasazi" -> Sound
        "taboo" -> Taboo
        "spy" -> Spy
        "forehead" -> Forehead
        "esm_ramz" -> Key
        "proverb" -> Proverb
        "nofoozi" -> Hat
        "mafia" -> Moon
        "who_am_i" -> Who
        "backgammon" -> Backgammon
        "ludo" -> Ludo
        "dooz" -> Dooz
        "hokm" -> Hokm
        "shelem" -> Shelem
        "uno" -> Uno
        else -> null
    }
}

/** نمایش یک آیکون خطی با رنگ دلخواه */
@Composable
fun KiIcon(icon: ImageVector, tint: Color, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = modifier.size(size))
}
