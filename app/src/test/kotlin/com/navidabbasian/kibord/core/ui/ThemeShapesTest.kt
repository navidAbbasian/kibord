package com.navidabbasian.kibord.core.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.navidabbasian.kibord.core.ui.theme.KiBackdrop
import com.navidabbasian.kibord.core.ui.theme.KiStyle
import com.navidabbasian.kibord.core.ui.theme.KiStyleHolder
import com.navidabbasian.kibord.core.ui.theme.kiRound
import com.navidabbasian.kibord.core.ui.theme.kiShape
import com.navidabbasian.kibord.core.ui.theme.kiShapePercent
import com.navidabbasian.kibord.core.ui.theme.kiTilt
import com.navidabbasian.kibord.core.ui.theme.skinOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** رفتار توکن‌های سبک: شکل، کجی و اندازه‌ی گوشه‌ها */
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
        with(KiStyle.PATOGH); assertTrue(kiShape(16.dp) is RoundedCornerShape)
    }

    @Test fun pillsAndRoundsFollowTheStyleToo() {
        with(KiStyle.PATOGH)
        assertTrue(kiShapePercent(50) is RoundedCornerShape && kiRound is RoundedCornerShape)
        with(KiStyle.CLASSIC)
        assertEquals(androidx.compose.foundation.shape.CircleShape, kiRound)
        with(KiStyle.RETRO)
        assertTrue(kiShapePercent(50) is RoundedCornerShape)
    }

    @Test fun tiltScalesPerStyle() {
        with(KiStyle.PATOGH); assertEquals(0f, kiTilt(2f), 0f)
        with(KiStyle.CLASSIC); assertEquals(2f, kiTilt(2f), 1e-6f)
        with(KiStyle.RETRO); assertTrue(kiTilt(2f) in 0.1f..1.9f)
    }

    @Test fun skinTokensAreDistinctPerStyle() {
        assertEquals(KiBackdrop.SUNBURST, skinOf(KiStyle.RETRO).backdrop)
        val patogh = skinOf(KiStyle.PATOGH)
        assertEquals(KiBackdrop.PLAIN, patogh.backdrop)
        assertEquals(KiBackdrop.SOFT, skinOf(KiStyle.CLASSIC).backdrop)
        assertEquals(1.dp, patogh.borderWidth)
        assertEquals(0.dp, patogh.shadowOffset)
        assertTrue(skinOf(KiStyle.RETRO).shadowOffset > 0.dp)
    }

    @Test fun patoghCornersAreSofterThanRetro() {
        fun radius(style: KiStyle): Float {
            with(style)
            val shape = kiShape(20.dp).createOutline(Size(200f, 100f), LayoutDirection.Ltr, density)
            return (shape as Outline.Rounded).roundRect.topLeftCornerRadius.x
        }
        assertEquals(40f, radius(KiStyle.PATOGH), 0.1f)
        assertTrue(radius(KiStyle.RETRO) < radius(KiStyle.PATOGH))
    }
}
