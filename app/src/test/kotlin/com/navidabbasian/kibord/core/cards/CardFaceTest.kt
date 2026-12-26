package com.navidabbasian.kibord.core.cards

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-mdpi")
class CardFaceTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun allFacesMapToTheWebSheetInOrder() {
        val faces = buildList {
            for (suit in listOf(Suit.SPADES, Suit.HEARTS, Suit.DIAMONDS, Suit.CLUBS)) {
                for (rank in Rank.entries.sortedBy { if (it == Rank.ACE) 1 else it.order })
                    add(DeskCard(Card(suit,rank)))
            }
        }
        assertEquals((0..51).toList(), faces.map { it.tile })
        val sample = listOf(15,22,19,13,44,40,27,0,9,10,37,35,40,36,26,38)
        rule.setContent {
            Column(Modifier.background(Color(0xff3d3b44)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                for (row in sample.chunked(4)) Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (i in row) DeskFace(faces[i],64.dp)
                }
            }
        }
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val image = Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
        view.draw(Canvas(image))
        if (System.getenv("CARD_SHOTS") == "1") {
            File("build/cards.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
        }
        assertTrue((0 until image.height).count { image.getPixel(52,it) == 0xffff424e.toInt() } > 15)
    }
}
