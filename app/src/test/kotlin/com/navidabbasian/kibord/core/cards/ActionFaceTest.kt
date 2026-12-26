package com.navidabbasian.kibord.core.cards

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.navidabbasian.kibord.games.uno.engine.*
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** CARD_SHOTS=1 exports the existing Android action faces for the web client. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w800dp-h1000dp-mdpi")
class ActionFaceTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun renderSpecialCards() {
        val actions = listOf(UnoKind.SKIP, UnoKind.REVERSE, UnoKind.DRAW_TWO,
            UnoKind.SHIFT, UnoKind.BATTERY, UnoKind.ASSIST)
        val cards = buildList {
            for (color in listOf(UnoColor.RED, UnoColor.YELLOW, UnoColor.GREEN, UnoColor.BLUE))
                for (kind in actions) add(DeskCard(UnoCard(size,kind,color)))
            add(DeskCard(UnoCard(size,UnoKind.WILD,null)))
            add(DeskCard(UnoCard(size,UnoKind.WILD_DRAW_FOUR,null)))
        }
        rule.setContent {
            Column {
                for (row in cards.chunked(6)) Row {
                    for (card in row) DeskFace(card,120.dp)
                }
            }
        }
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val image = Bitmap.createBitmap(720,850,Bitmap.Config.ARGB_8888)
        view.draw(Canvas(image))
        assertTrue((0..4).map { image.getPixel(32,it*170+53) }.distinct().size == 5)
        if (System.getenv("CARD_SHOTS") == "1") {
            File("build/action_faces.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
        }
    }
}
