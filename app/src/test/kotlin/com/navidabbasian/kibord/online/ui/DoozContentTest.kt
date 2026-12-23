package com.navidabbasian.kibord.online.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.LayoutDirection
import com.navidabbasian.kibord.core.ui.theme.KiBordTheme
import com.navidabbasian.kibord.online.DoozUi
import com.navidabbasian.kibord.protocol.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-mdpi")
class DoozContentTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val ui = mutableStateOf(DoozUi(connected = true))
    private val sent = mutableListOf<DoozRequest>()
    private val match = DoozMatch("test", true, "نیما", false, "X", "X", "X..O.....", 2, 3, 21)

    private fun start(guest: Boolean = false) {
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                KiBordTheme {
                    DoozContent(UserDto("1", "ali", "علی", guest), ui.value, { sent.add(it) }, {})
                }
            }
        }
    }

    private fun tap(text: String) = rule.onNodeWithText(text).performScrollTo().performClick()

    @Test fun guestsSeeFriendlyOnlyAndBotIsOptIn() {
        start(guest = true)
        rule.onNodeWithText("پیدا کردن حریف رتبه‌دار").assertDoesNotExist()
        tap("حریف تصادفی")
        rule.runOnIdle {
            assertEquals(DoozRequest.Queue(false), sent.single())
            ui.value = DoozUi(DoozState(waiting = DoozWaiting(false, 30, 400)), true)
        }
        tap("بازی با ربات · بدون رتبه")
        rule.runOnIdle { assertEquals(DoozRequest.Bot, sent.last()) }
    }

    @Test fun serverSequenceAndTurnGateTapsAndResignationNeedsConfirmation() {
        ui.value = DoozUi(DoozState(match = match), true)
        start()
        fun board() = rule.onNodeWithContentDescription("صفحهٔ دوز").performScrollTo()
        board().performTouchInput { click(center) }
        rule.runOnIdle {
            assertEquals(DoozRequest.Move("test", 3, 4), sent.single())
            ui.value = DoozUi(DoozState(match = match.copy(turn = "O")), true)
        }
        board().performTouchInput { click(Offset(20f, 20f)) }
        tap("تسلیم")
        rule.runOnIdle { assertEquals(1, sent.size) }
        rule.onNodeWithText("تسلیم می‌شم").performClick()
        rule.runOnIdle { assertEquals(DoozRequest.Resign("test"), sent.last()) }
    }

    @Test fun rankTableIncludesPersonalPositionOutsideTopHundred() {
        val mine = DoozRank("علی", DoozScore(1099, 17), 132, true)
        ui.value = DoozUi(DoozState(table = DoozTable(false, listOf(mine.copy(position = 1)), mine, 200)), true)
        start()
        rule.onNodeWithText("رتبهٔ ۱۳۲", substring = true).assertExists()
        tap("همیشگی")
        rule.runOnIdle { assertEquals(DoozRequest.Ranks(true), sent.single()) }
    }
}
