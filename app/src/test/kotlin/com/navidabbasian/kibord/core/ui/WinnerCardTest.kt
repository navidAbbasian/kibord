package com.navidabbasian.kibord.core.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.navidabbasian.kibord.core.share.WinnerCard
import com.navidabbasian.kibord.core.ui.theme.KiStyle
import com.navidabbasian.kibord.core.ui.theme.KiStyleHolder
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** کارت اشتراک برنده در هر سبک ساخته می‌شود، ابعاد ثابت دارد و پس‌زمینه‌اش از پالت همان سبک است */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class WinnerCardTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @After fun reset() { KiStyleHolder.current = KiStyle.Default }

    private fun render(style: KiStyle): android.graphics.Bitmap {
        KiStyleHolder.current = style
        return WinnerCard.draw(ctx, "اسم فامیل", "✍️", "علی", listOf("علی" to "۴۰", "سارا" to "۳۰", "رضا" to "۱۰"))
    }

    @Test fun everyStyleRendersACardOfTheSameSize() {
        val sizes = KiStyle.entries.map { render(it).let { b -> b.width to b.height } }.toSet()
        assertEquals("all styles share one size", 1, sizes.size)
    }

    @Test fun skinnedCardsUseTheirOwnBackground() {
        val corner = { s: KiStyle -> render(s).getPixel(2, 2) }
        val pixels = listOf(KiStyle.RETRO, KiStyle.PIXEL, KiStyle.GRAFFITI, KiStyle.CLASSIC, KiStyle.SWISS).map(corner)
        assertEquals("each style has its own backdrop colour", pixels.toSet().size, pixels.size)
    }

    @Test fun cardIsNotBlankAndHasInk() {
        val b = render(KiStyle.PIXEL)
        val bg = b.getPixel(2, 2)
        var different = 0
        for (y in 0 until b.height step 40) for (x in 0 until b.width step 40) if (b.getPixel(x, y) != bg) different++
        assertTrue("card should draw content over the background ($different samples)", different > 20)
        assertNotEquals(0, different)
        val dir = File("build/theme-shots").apply { mkdirs() }
        if (System.getenv("THEME_SHOTS") == "1") {
            for (s in listOf(KiStyle.RETRO, KiStyle.PIXEL, KiStyle.GRAFFITI)) {
                File(dir, "winner-${s.key}.png").outputStream().use { render(s).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }
}
