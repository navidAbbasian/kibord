package com.navidabbasian.kibord.core.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import android.graphics.Canvas
import androidx.compose.ui.unit.dp
import com.navidabbasian.kibord.core.ui.components.GlassCard
import com.navidabbasian.kibord.core.ui.components.KButton
import com.navidabbasian.kibord.core.ui.components.KButtonStyle
import com.navidabbasian.kibord.core.ui.components.KiBackground
import com.navidabbasian.kibord.core.ui.components.StickerTitle
import com.navidabbasian.kibord.core.ui.components.Text
import com.navidabbasian.kibord.core.ui.theme.KiBordTheme
import com.navidabbasian.kibord.core.ui.theme.KiStyle
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * رندر نمونه‌ی هر سبک (روشن و تیره) به PNG برای بازبینی چشمی.
 * خروجی: build/theme-shots/<style>-<light|dark>.png
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h720dp-xhdpi")
class ThemeShowcaseTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    /** رندر تصویری کند است؛ فقط با THEME_SHOTS=1 اجرا می‌شود (بازبینی چشمیِ تم‌ها) */
    @Before fun onlyWhenAsked() = assumeTrue(System.getenv("THEME_SHOTS") == "1")

    @Composable
    private fun Showcase() {
        KiBackground {
            Column(
                modifier = Modifier.fillMaxSize().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                StickerTitle(text = "کی برد؟")
                GlassCard(modifier = Modifier.padding(0.dp), strong = true) {
                    Text("کارت نمونه — متن فارسی ۱۲۳", modifier = Modifier.padding(16.dp), color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface)
                }
                KButton(text = "شروع بازی", onClick = {})
                KButton(text = "تنظیمات", onClick = {}, style = KButtonStyle.Glass)
                KButton(text = "خروج", onClick = {}, style = KButtonStyle.Outline)
                KButton(text = "حذف", onClick = {}, style = KButtonStyle.Danger)
            }
        }
    }

    private fun shoot(style: KiStyle, dark: Boolean) {
        rule.mainClock.autoAdvance = false
        rule.setContent { KiBordTheme(darkTheme = dark, style = style) { Showcase() } }
        rule.mainClock.advanceTimeBy(600)
        val view = rule.activity.window.decorView
        val w = view.width.coerceAtLeast(1)
        val h = view.height.coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        val dir = File("build/theme-shots").apply { mkdirs() }
        File(dir, "${style.key}-${if (dark) "dark" else "light"}.png").outputStream().use {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test fun swissLight() = shoot(KiStyle.SWISS, false)
    @Test fun swissDark() = shoot(KiStyle.SWISS, true)
    @Test fun classicLight() = shoot(KiStyle.CLASSIC, false)
    @Test fun classicDark() = shoot(KiStyle.CLASSIC, true)
    @Test fun retroLight() = shoot(KiStyle.RETRO, false)
    @Test fun retroDark() = shoot(KiStyle.RETRO, true)
    @Test fun pixelLight() = shoot(KiStyle.PIXEL, false)
    @Test fun pixelDark() = shoot(KiStyle.PIXEL, true)
    @Test fun graffitiLight() = shoot(KiStyle.GRAFFITI, false)
    @Test fun graffitiDark() = shoot(KiStyle.GRAFFITI, true)
}
