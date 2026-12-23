package com.navidabbasian.kibord.online.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.LayoutDirection
import com.navidabbasian.kibord.core.ui.theme.KiBordTheme
import com.navidabbasian.kibord.online.ArenaUi
import com.navidabbasian.kibord.protocol.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="w360dp-h640dp-mdpi")
class ArenaContentTest {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    private val ui=mutableStateOf(ArenaUi(connected=true))
    private val sent=mutableListOf<Command>()
    private fun start(guest: Boolean=false) {
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                KiBordTheme {
                    ArenaContent(UserDto("1","sara","سارا",guest),ui.value,{sent.add(it)},{})
                }
            }
        }
    }

    private fun tap(text: String) = rule.onNodeWithText(text,substring=true).performScrollTo().performClick()

    @Test fun gameAndSeatCountReachServer() {
        start()
        tap("منچ")
        tap("۴ نفر")
        tap("پیدا کردن حریف رتبه‌دار")
        rule.runOnIdle { assertEquals(Command(Op.QUEUE,GameKind.LUDO,4,true),sent.single()) }
    }

    @Test fun guestAndInvitation() {
        start(true)
        tap("تخته‌نرد")
        rule.onNodeWithText("پیدا کردن حریف رتبه‌دار").assertDoesNotExist()
        tap("حریف تصادفی")
        rule.runOnIdle { assertEquals(Command(Op.QUEUE,GameKind.BACKGAMMON),sent.single()) }
    }

    @Test fun invitationDoesNotRequireTyping() {
        ui.value=ArenaUi(ArenaState(invitations=listOf(Invite("sara","ABCDEF",GameKind.HOKM))),true)
        start()
        tap("قبول دعوت")
        rule.runOnIdle { assertEquals(Command(Op.JOIN,value="ABCDEF"),sent.single()) }
    }

    @Test fun dailyRewardAndWearAreSeparate() {
        ui.value=ArenaUi(ArenaState(wallet=Wallet(coins=0,items=listOf("🌿"))),true)
        start()
        tap("فروشگاه")
        tap("دریافت ۲۰ سکه")
        tap("انتخاب")
        rule.runOnIdle {
            assertEquals(listOf(Command(Op.DAILY),Command(Op.WEAR,value="🌿")),sent)
        }
    }
}
