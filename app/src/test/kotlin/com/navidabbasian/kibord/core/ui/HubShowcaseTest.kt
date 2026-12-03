package com.navidabbasian.kibord.core.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.navidabbasian.kibord.core.ui.components.KiBackground
import com.navidabbasian.kibord.core.ui.theme.KiBordTheme
import com.navidabbasian.kibord.core.ui.theme.KiStyle
import com.navidabbasian.kibord.hub.HubScreen
import com.navidabbasian.kibord.hub.SettingsScreen
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** رندر صفحه‌های واقعی اپ (هاب، تنظیمات) در هر سبک برای بازبینی چشمی: build/theme-shots/hub-*.png */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h900dp-xhdpi")
class HubShowcaseTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    /** رندر تصویری کند است؛ فقط با THEME_SHOTS=1 اجرا می‌شود (بازبینی چشمیِ تم‌ها) */
    @Before fun onlyWhenAsked() = assumeTrue(System.getenv("THEME_SHOTS") == "1")

    private fun shoot(name: String, style: KiStyle, dark: Boolean, screen: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent { KiBordTheme(darkTheme = dark, style = style) { KiBackground { screen() } } }
        rule.mainClock.advanceTimeBy(1500)
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        val dir = File("build/theme-shots").apply { mkdirs() }
        File(dir, "$name-${style.key}-${if (dark) "dark" else "light"}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun hubRetroLight() = shoot("hub", KiStyle.RETRO, false) { HubScreen(onOpenGame = {}) }
    @Test fun hubPixelDark() = shoot("hub", KiStyle.PIXEL, true) { HubScreen(onOpenGame = {}) }
    @Test fun hubGraffitiDark() = shoot("hub", KiStyle.GRAFFITI, true) { HubScreen(onOpenGame = {}) }
    @Test fun hubGraffitiLight() = shoot("hub", KiStyle.GRAFFITI, false) { HubScreen(onOpenGame = {}) }
    @Test fun settingsPixelDark() = shoot("settings", KiStyle.PIXEL, true) { SettingsScreen() }
    @Test fun settingsRetroLight() = shoot("settings", KiStyle.RETRO, false) { SettingsScreen() }
}
