package com.navidabbasian.kibord.core.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.navidabbasian.kibord.core.ui.theme.KiBackdrop
import com.navidabbasian.kibord.core.ui.theme.KiShapeKind
import com.navidabbasian.kibord.core.ui.theme.KiStyle
import com.navidabbasian.kibord.core.ui.theme.KiStyleHolder
import com.navidabbasian.kibord.core.ui.theme.PixelShape
import com.navidabbasian.kibord.core.ui.theme.kiRound
import com.navidabbasian.kibord.core.ui.theme.kiShape
import com.navidabbasian.kibord.core.ui.theme.kiShapePercent
import com.navidabbasian.kibord.core.ui.theme.kiTilt
import com.navidabbasian.kibord.core.ui.theme.skinOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** رفتار توکن‌های سبک: شکل، کجی و ساختار خودِ شکل پله‌ای */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ThemeShapesTest {

    private val density = Density(2f)

    @After fun reset() { KiStyleHolder.current = KiStyle.Default }

    private fun with(style: KiStyle) { KiStyleHolder.current = style }

    @Test fun shapeKindPerStyle() {
        with(KiStyle.CLASSIC); assertTrue(kiShape(16.dp) is RoundedCornerShape)
        with(KiStyle.RETRO); assertTrue(kiShape(16.dp) is RoundedCornerShape)
        with(KiStyle.PIXEL); assertTrue(kiShape(16.dp) is PixelShape)
    }

    @Test fun pillsAndRoundsFollowTheStyleToo() {
        with(KiStyle.PIXEL)
        assertTrue(kiShapePercent(50) is PixelShape && kiRound is PixelShape)
        with(KiStyle.CLASSIC)
        assertEquals(androidx.compose.foundation.shape.CircleShape, kiRound)
        with(KiStyle.RETRO)
        assertTrue(kiShapePercent(50) is RoundedCornerShape)
    }

    @Test fun tiltScalesPerStyle() {
        with(KiStyle.PIXEL); assertEquals(0f, kiTilt(2f), 0f)
        with(KiStyle.CLASSIC); assertEquals(2f, kiTilt(2f), 1e-6f)
        with(KiStyle.RETRO); assertTrue(kiTilt(2f) in 0.1f..1.9f)
    }

    @Test fun skinTokensAreDistinctPerStyle() {
        assertEquals(KiBackdrop.SUNBURST, skinOf(KiStyle.RETRO).backdrop)
        assertEquals(KiBackdrop.PIXEL_GRID, skinOf(KiStyle.PIXEL).backdrop)
        assertEquals(KiBackdrop.SOFT, skinOf(KiStyle.CLASSIC).backdrop)
        for (s in listOf(KiStyle.RETRO, KiStyle.PIXEL)) {
            assertTrue("$s has thick border", skinOf(s).borderWidth >= 3.dp)
            assertTrue("$s has hard shadow", skinOf(s).shadowOffset > 0.dp)
            assertTrue(s.skinned)
        }
        assertFalse(KiStyle.CLASSIC.skinned)
        assertEquals(0.dp, skinOf(KiStyle.CLASSIC).shadowOffset)
        assertEquals(KiShapeKind.PIXEL, skinOf(KiStyle.PIXEL).shapeKind)
    }

    @Test fun pixelShapeStaysInsideItsBoundsAndKeepsStraightEdges() {
        for (steps in 1..3) {
            val o = PixelShape(unit = 3.dp, steps = steps).createOutline(Size(200f, 100f), LayoutDirection.Ltr, density) as Outline.Generic
            val b = o.path.getBounds()
            assertEquals(0f, b.left, 0.01f); assertEquals(0f, b.top, 0.01f)
            assertEquals(200f, b.right, 0.01f); assertEquals(100f, b.bottom, 0.01f)
        }
    }

    /** نقطه داخل شکل است؟ (از Region اندروید با کلیپِ کل کادر) */
    private fun Outline.Generic.has(x: Int, y: Int, w: Int, h: Int): Boolean {
        val region = android.graphics.Region()
        region.setPath(path.asAndroidPath(), android.graphics.Region(0, 0, w, h))
        return region.contains(x, y)
    }

    @Test fun pixelShapeCutsTheCorners() {
        val o = PixelShape(unit = 3.dp, steps = 2).createOutline(Size(200f, 100f), LayoutDirection.Ltr, density) as Outline.Generic
        // گوشه‌ی دقیقِ بالا-چپ و پایین-راست بیرون از شکل است؛ مرکز و لبه‌ی میانی داخل آن
        assertFalse(o.has(0, 0, 200, 100))
        assertFalse(o.has(199, 99, 200, 100))
        assertTrue(o.has(100, 50, 200, 100))
        assertTrue(o.has(100, 0, 200, 100))
    }

    @Test fun pixelShapeOnTinyBoxesDoesNotInvert() {
        val o = PixelShape(unit = 3.dp, steps = 3).createOutline(Size(8f, 8f), LayoutDirection.Ltr, density) as Outline.Generic
        val b = o.path.getBounds()
        assertTrue(b.width in 0f..8.01f && b.height in 0f..8.01f)
    }
}
