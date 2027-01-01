package com.navidabbasian.kibord.core.ui

import androidx.compose.ui.graphics.Color
import com.navidabbasian.kibord.core.ui.theme.*
import com.navidabbasian.kibord.core.ui.theme.KiStyle
import com.navidabbasian.kibord.core.ui.theme.PatoghDark
import com.navidabbasian.kibord.core.ui.theme.PatoghLight
import com.navidabbasian.kibord.core.ui.theme.RetroDark
import com.navidabbasian.kibord.core.ui.theme.RetroLight
import com.navidabbasian.kibord.core.ui.theme.accentFor
import com.navidabbasian.kibord.core.ui.theme.bestContent
import com.navidabbasian.kibord.core.ui.theme.contrastRatio
import com.navidabbasian.kibord.core.ui.theme.paletteFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** خوانایی سه سبک تازه با اعداد قفل می‌شود: هر رنگ‌آمیزی ناخوانا تست را می‌شکند */
class ThemeContrastTest {

    private val palettes = mapOf(
        "clay-light" to ClayLight, "clay-dark" to ClayDark,
        "comic-light" to ComicLight, "comic-dark" to ComicDark,
        "retro-light" to RetroLight, "retro-dark" to RetroDark,
        "patogh-light" to PatoghLight, "patogh-dark" to PatoghDark,
    )

    private fun check(name: String, fg: Color, bg: Color, min: Float) {
        val r = contrastRatio(fg, bg)
        assertTrue("$name: contrast %.2f < %.1f".format(r, min), r >= min)
    }

    @Test fun bodyTextIsReadableOnBackgroundAndSurfaces() {
        palettes.forEach { (n, p) ->
            check("$n text/background", p.text, p.background, 4.5f)
            check("$n text/surface", p.text, p.surface, 4.5f)
            check("$n text/surfaceHigh", p.text, p.surfaceHigh, 4.5f)
            check("$n textSoft/surface", p.textSoft, p.surface, 4.5f)
            check("$n textSoft/background", p.textSoft, p.background, 4.5f)
        }
    }

    @Test fun textOnFilledControlsIsReadable() {
        palettes.forEach { (n, p) ->
            check("$n onPrimary/primary", p.onPrimary, p.primary, 4.5f)
            check("$n onSecondary/secondary", p.onSecondary, p.secondary, 4.5f)
            check("$n onTertiary/tertiary", p.onTertiary, p.tertiary, 4.5f)
            check("$n onDanger/danger", p.onDanger, p.danger, 4.5f)
        }
    }

    @Test fun gameAccentsKeepWhiteTextReadableAndStayVisible() {
        // صفحه‌های قدیمی روی اکسنت متن سفید می‌گذارند: باید ≥ ۳ باشد (متن درشت)
        palettes.forEach { (n, p) ->
            assertEquals("$n accents", 8, p.accents.size)
            p.accents.forEachIndexed { i, a ->
                check("$n accent[$i] vs white", Color.White, a, 3.0f)
                check("$n accent[$i] vs background", a, p.background, 1.6f)
            }
        }
    }

    @Test fun inkFrameIsClearlyVisibleAgainstSurfaces() {
        palettes.forEach { (n, p) ->
            check("$n ink/background", p.ink, p.background, 4.5f)
            check("$n ink/surface", p.ink, p.surface, 4.5f)
        }
    }

    @Test fun teamColorsAreDistinctAndEightStrong() {
        palettes.forEach { (n, p) ->
            assertEquals("$n teamColors", 8, p.teamColors.size)
            assertEquals("$n teamColors unique", 8, p.teamColors.toSet().size)
            // رنگ تیم‌ها هر دو متن را پشتیبانی می‌کنند: دست‌کم یکی از مشکی/سفید ≥ ۴٫۵
            p.teamColors.forEachIndexed { i, c ->
                val best = maxOf(contrastRatio(Color.White, c), contrastRatio(Color(0xFF111111), c))
                assertTrue("$n team[$i] best text contrast %.2f".format(best), best >= 4.5f)
            }
        }
    }

    @Test fun paletteLookupOnlyForSkinnedStyles() {
        assertNull(paletteFor(KiStyle.CLASSIC, false))
        for (s in KiStyle.entries.filter { it.skinned }) {
            assertNotNull(paletteFor(s, true))
            assertNotNull(paletteFor(s, false))
            assertTrue(paletteFor(s, true)!!.dark && !paletteFor(s, false)!!.dark)
        }
    }

    @Test fun classicAccentsMapIntoThePalette() {
        val kalamz = Color(0xFFF98BA0) // صورتی
        val gande = Color(0xFF63D8C7) // فیروزه‌ای
        val dor = Color(0xFFFFB169) // نارنجی
        for ((n, p) in palettes) {
            listOf(kalamz, gande, dor).forEach { assertTrue("$n maps into palette", p.accentFor(it) in p.accents) }
        }
        // بازی‌های با رنگ‌های متفاوت اکسنت‌های متفاوت می‌گیرند (هویت هر بازی از بین نمی‌رود)
        val mapped = listOf(kalamz, gande, dor, Color(0xFF7FB5F5), Color(0xFF8FB33E)).map { RetroLight.accentFor(it) }
        assertTrue("distinct accents expected, got ${mapped.toSet().size}", mapped.toSet().size >= 4)
    }

    @Test fun bestContentPicksTheMoreReadableColor() {
        assertEquals(Color.White, bestContent(Color(0xFF1D2B53)))
        assertEquals(Color(0xFF111111), bestContent(Color(0xFFFFEC27)))
    }

    @Test fun keysRoundTripAndUnknownFallsBackToDefault() {
        KiStyle.entries.forEach { assertEquals(it, KiStyle.fromKey(it.key)) }
        assertEquals(KiStyle.Default, KiStyle.fromKey("nope"))
        assertEquals(KiStyle.Default, KiStyle.fromKey(null))
        assertEquals(setOf("classic", "retro", "patogh", "clay", "comic"), KiStyle.entries.map { it.key }.toSet())
        // کلیدِ ذخیره‌شده‌ی سبک‌های حذف‌شده به پیش‌فرض برمی‌گردد (کاربرانِ قبلی با سوئیسی/گرافیتی)
        assertEquals(KiStyle.PATOGH, KiStyle.fromKey("swiss"))
        assertEquals(KiStyle.PATOGH, KiStyle.fromKey("graffiti"))
        assertEquals(KiStyle.PATOGH, KiStyle.Default)
        assertEquals(KiStyle.PATOGH, KiStyle.fromKey("pixel"))
    }
}
