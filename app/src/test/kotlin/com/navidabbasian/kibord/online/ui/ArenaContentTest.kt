package com.navidabbasian.kibord.online.ui

import androidx.activity.ComponentActivity
import com.navidabbasian.kibord.games.backgammon.engine.*
import com.navidabbasian.kibord.games.ludo.engine.*
import com.navidabbasian.kibord.core.cards.*
import com.navidabbasian.kibord.games.uno.engine.*
import com.navidabbasian.kibord.games.khaj.*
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

    @Test fun privateDutchMatchUsesChosenLength() {
        ui.value=ArenaUi(ArenaState(variantsEnabled=true),connected=true)
        start(true)
        tap("تخته‌نرد")
        tap("هلندی")
        rule.onNodeWithText("۵").performScrollTo().performClick()
        tap("ساخت اتاق و دعوت")
        rule.runOnIdle { assertEquals(Command(Op.HOST,GameKind.BACKGAMMON,variant=GameVariant.DUTCH,goal=5),sent.single()) }
    }

    @Test fun onlineMercilessMatchUsesModeAndSeatCount() {
        ui.value=ArenaUi(ArenaState(variantsEnabled=true),connected=true)
        start()
        tap("اونو")
        tap("بی‌رحم")
        tap("۴ نفر")
        rule.onNodeWithText("۲۰۰").performScrollTo().performClick()
        tap("پیدا کردن حریف رتبه‌دار")
        rule.runOnIdle { assertEquals(Command(Op.QUEUE,GameKind.UNO,4,true,variant=GameVariant.MERCILESS,goal=200),sent.single()) }
    }

    @Test fun privateGridSeriesUsesFiveWins() {
        ui.value=ArenaUi(ArenaState(variantsEnabled=true),connected=true)
        start(true)
        tap("دوز")
        rule.onNodeWithText("۵").performScrollTo().performClick()
        tap("ساخت اتاق و دعوت")
        rule.runOnIdle { assertEquals(Command(Op.HOST,GameKind.DOOZ,goal=5),sent.single()) }
    }

    @Test fun ludoCombinesBothHouseRules() {
        ui.value=ArenaUi(ArenaState(variantsEnabled=true),connected=true)
        start(true)
        tap("منچ")
        tap("امن و آزاد")
        tap("۳ نفر")
        tap("ساخت اتاق و دعوت")
        rule.runOnIdle { assertEquals(Command(Op.HOST, GameKind.LUDO, 3, variant=GameVariant.SAFE_UNLIMITED),sent.single()) }
    }

    @Test fun sevenOpensOnlyOtherSeatsForSwap() {
        table(GameKind.UNO,Scene("اونو",moves=listOf(Choice("swap/1","تعویض",to=1)),
            table=listOf("1 · 3 برگ","2 · 2 برگ")))
        start()
        rule.onNodeWithText("نیما · ۲ کارت").performClick()
        rule.runOnIdle { assertEquals(Command(Op.PLAY,id="m",seq=2,value="swap/1"),sent.single()) }
    }

    @Test fun offlineScoreWaitsForExplicitContinue() {
        val model=KhajModel()
        repeat(48) {
            val (card, take)=KhajRules.bot(model.game)
            model.play(card,take)
        }
        assertTrue(model.reviewing)
        val before=model.game
        val (card,take)=KhajRules.bot(before)
        model.play(card,take)
        assertSame(before,model.game)
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                KiBordTheme { KhajGame({},model) }
            }
        }
        rule.onNodeWithText("پایان دست ۱").assertExists()
        rule.onNodeWithText("مجموع").assertExists()
        rule.onNodeWithText("شروع دست ۲").performScrollTo().performClick()
        rule.onNodeWithText("پایان دست ۱").assertDoesNotExist()
        rule.onNodeWithText("دست تو",substring=true).assertExists()
        rule.runOnIdle { assertFalse(model.reviewing) }
    }

    @Test fun khajScoringBlocksHandUntilClockResumes() {
        val state = com.navidabbasian.kibord.games.khaj.KhajRules.start()
        val view = state.view().copy(points=listOf(8,12),scores=listOf(8,12),round=2)
        val match=GameView("m",GameKind.KHAJ,false,listOf(Person("sara","سارا"),Person("nima","نیما")),
            1,1,48,30,Scene("خاج",khaj=view,cards=state.hands[1]),breakMillis=7000)
        ui.value=ArenaUi(ArenaState(match=match),true)
        start()
        rule.onNodeWithText("پایان دست ۱").assertExists()
        rule.onNodeWithText("+۱۲").assertExists()
        rule.onNodeWithText("شروع دست ۲",substring=true).assertExists()
        rule.onNodeWithText("دست تو",substring=true).assertDoesNotExist()
        rule.runOnIdle { ui.value=ArenaUi(ArenaState(match=match.copy(breakMillis=0)),true) }
        rule.onNodeWithText("دست تو",substring=true).assertExists()
        rule.onNodeWithText("پایان دست ۱").assertDoesNotExist()
    }

    @Test fun gameAndSeatCountReachServer() {
        start()
        tap("منچ")
        tap("۴ نفر")
        tap("پیدا کردن حریف رتبه‌دار")
        rule.runOnIdle { assertEquals(Command(Op.QUEUE,GameKind.LUDO,4,true),sent.single()) }
    }

    @Test fun olderServerKeepsFourSeatHokmOnline() {
        ui.value=ArenaUi(ArenaWire.state("{}"),connected=true)
        start()
        tap("حکم")
        tap("۳ نفر · مردابادی")
        rule.onNodeWithText("این حالت حکم هنوز",substring=true).assertExists()
        rule.onNodeWithText("پیدا کردن حریف رتبه‌دار").assertDoesNotExist()
        rule.onNodeWithText("۴ نفر").performScrollTo().performClick()
        tap("پیدا کردن حریف رتبه‌دار")
        rule.runOnIdle { assertEquals(Command(Op.QUEUE,GameKind.HOKM,4,true),sent.single()) }
    }

    @Test fun olderServerCannotQueueUnknownGame() {
        ui.value=ArenaUi(ArenaWire.state("{}"),connected=true)
        start()
        tap("۷ خاج")
        rule.onNodeWithText("۷ خاج آنلاین هنوز",substring=true).assertExists()
        rule.onNodeWithText("ساخت اتاق و دعوت").assertDoesNotExist()
        rule.onNodeWithText("حریف تصادفی",substring=true).assertDoesNotExist()
        rule.runOnIdle { assertTrue(sent.isEmpty()) }
    }

    @Test fun mordabadiHasItsOwnQueue() {
        ui.value=ArenaUi(ArenaState(extendedCards=true),connected=true)
        start()
        tap("حکم")
        tap("۳ نفر · مردابادی")
        tap("پیدا کردن حریف رتبه‌دار")
        rule.runOnIdle { assertEquals(Command(Op.QUEUE,GameKind.HOKM,3,true),sent.single()) }
    }

    @Test fun twoPlayerHokmRoom() {
        ui.value=ArenaUi(ArenaState(extendedCards=true),connected=true)
        start()
        tap("حکم")
        tap("۲ نفر")
        tap("ساخت اتاق و دعوت")
        rule.runOnIdle { assertEquals(Command(Op.HOST,GameKind.HOKM,2),sent.single()) }
    }

    @Test fun khajSelectsBeforePlayingAndConfirmsAmbiguousCapture() {
        val hand = listOf(Card(Suit.SPADES,Rank.FIVE))
        val floor = listOf(Card(Suit.CLUBS,Rank.TWO),Card(Suit.DIAMONDS,Rank.FOUR),Card(Suit.HEARTS,Rank.SIX))
        val view = com.navidabbasian.kibord.games.khaj.KhajRules.start().copy(table=floor).view()
        table(GameKind.KHAJ,Scene("۷ خاج",listOf(Choice("S5","۵")),cards=hand,khaj=view))
        start()
        val card = rule.onNodeWithContentDescription("پنج پیک")
        card.performClick()
        rule.runOnIdle { assertTrue(sent.isEmpty()) }
        card.performClick()
        rule.onAllNodesWithContentDescription("شش دل").onLast().performClick()
        rule.onNodeWithText("برداشتن").performClick()
        rule.runOnIdle { assertEquals(Command(Op.PLAY,id="m",seq=2,value="S5",target="H6"),sent.single()) }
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
        rule.onNodeWithText("فروشگاه").assertIsDisplayed().performClick()
        tap("دریافت ۲۰ سکه")
        tap("انتخاب")
        rule.runOnIdle {
            assertEquals(listOf(Command(Op.DAILY),Command(Op.WEAR,value="🌿")),sent)
        }
    }

    private fun table(game:GameKind,scene:Scene,seq:Int=1,turn:Int=0,seat:Int=0) {
        val people=listOf(Person("sara","سارا"),Person("nima","نیما"))
        ui.value=ArenaUi(ArenaState(match=GameView("m",game,false,people,seat,turn,seq,24,scene)),true)
    }

    private fun ludo() = LudoEngine.newGame(LudoColor.entries.map { c ->
        LudoSeat(c,if (c in listOf(LudoColor.RED,LudoColor.YELLOW)) LudoSeatKind.HUMAN else LudoSeatKind.EMPTY,c.name)
    })

    @Test fun ludoDieSendsExactlyOneRollAndDisplaysThePassedTurn() {
        val initial=ludo()
        table(GameKind.LUDO, Scene("",moves=listOf(Choice("roll","تاس بریز")),ludo=initial),seq=0)
        start()
        rule.onNodeWithContentDescription("تاس منچ").assertIsDisplayed().performClick()
        rule.runOnIdle {
            assertEquals(Command(Op.PLAY,id="m",seq=1,value="roll"),sent.single())
            val passed=LudoEngine.endTurn(LudoEngine.roll(initial,3))
            assertNull(passed.die)
            table(GameKind.LUDO,Scene("",ludo=passed,proof=RollProof("a","","",listOf(3))),turn=1)
        }
        rule.onNodeWithContentDescription("تاس منچ ۳").assertIsDisplayed().assertIsNotEnabled()
    }

    @Test fun backgammonShowsDoublesAndUsedDiceForTheOtherPlayer() {
        val board=BgEngine(BgRules.STANDARD).createGame().copy(phase=BgPhase.MOVING,turn=BgPlayer.WHITE,
            dice=listOf(5,5),remainingDice=listOf(5,5,5))
        table(GameKind.BACKGAMMON,Scene("",bg=board,cube=BgMatchRules.newMatch(3)),seat=1)
        start()
        rule.onAllNodesWithContentDescription("تاس ۵").assertCountEquals(3)
        rule.onNodeWithContentDescription("تاس ۵، مصرف‌شده").assertIsDisplayed()
        rule.onNodeWithText("تاس بریز").assertDoesNotExist()
    }

    @Test fun openingTieCanBeRolledAgainAndTheBoardShowsBothDice() {
        val board=BgEngine(BgRules.STANDARD).createGame()
            .copy(openingTie=true,openingDieWhite=2,openingDieBlack=2)
        table(GameKind.BACKGAMMON,Scene("",listOf(Choice("roll","تاس بریز")),bg=board,cube=BgMatchRules.newMatch(3)))
        start()
        rule.onAllNodesWithContentDescription("تاس ۲").assertCountEquals(2)
        rule.onNodeWithText("تاس بریز").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(Command(Op.PLAY,id="m",seq=2,value="roll"),sent.single()) }
    }

    @Test fun roomCodeAndFriendsAreReachableWithoutOpeningAGame() {
        start()
        tap("کد اتاق")
        rule.onNodeWithText("پیوستن به اتاق").assertIsNotEnabled()
        rule.onNodeWithContentDescription("بازگشت").performClick()
        rule.onNodeWithText("دوستان").performClick()
        rule.onNodeWithText("جست‌وجو").assertExists()
    }

    @Test fun changingColorUsesTheWildCardThatWasTapped() {
        val wild=UnoCard(27,UnoKind.WILD,null)
        val options=UnoColor.entries.map { Choice("27:${it.name}",it.name) }
        table(GameKind.UNO,Scene("اونو",moves=options,hand=listOf("تغییر رنگ"),colors=listOf(wild)))
        start()
        rule.onNodeWithContentDescription("تغییر رنگ").performScrollTo().performClick()
        rule.runOnIdle { assertTrue(sent.isEmpty()) }
        rule.onNodeWithText("قرمز").assertDoesNotExist()
        rule.onNodeWithContentDescription("تغییر رنگ").assertIsSelected().performClick()
        rule.onNodeWithText("قرمز").performClick()
        rule.runOnIdle { assertEquals(Command(Op.PLAY,id="m",seq=2,value="27:RED"),sent.single()) }
    }

    @Test fun onlyLegalCardsCanBeSelectedAndSecondTapCommits() {
        val cards=listOf(Card(Suit.HEARTS,Rank.ACE),Card(Suit.SPADES,Rank.TEN))
        table(GameKind.HOKM,Scene("حکم دل",listOf(Choice("HA","♥ A")),listOf("♥ A","♠ 10"),cards=cards))
        start()
        rule.onNodeWithContentDescription("ده پیک").assertHasNoClickAction()
        rule.onNodeWithContentDescription("آس دل").performScrollTo().performClick()
        rule.runOnIdle { assertTrue(sent.isEmpty()) }
        rule.onNodeWithContentDescription("آس دل").assertIsSelected().performClick()
        rule.runOnIdle { assertEquals(Command(Op.PLAY,id="m",seq=2,value="HA"),sent.single()) }
    }

    @Test fun aDragMustEndInTheMiddleOfTheDesk() {
        val card=Card(Suit.HEARTS,Rank.ACE)
        table(GameKind.HOKM,Scene("حکم دل",listOf(Choice("HA","♥ A")),cards=listOf(card)))
        start()
        val ace=rule.onNodeWithContentDescription(card.persianName).performScrollTo()
        ace.performTouchInput { swipe(center,center+androidx.compose.ui.geometry.Offset(65f,0f),260) }
        rule.runOnIdle { assertTrue(sent.isEmpty()) }
        val destination=rule.onNodeWithTag("card-table-center").fetchSemanticsNode().boundsInRoot.center
        val origin=ace.fetchSemanticsNode().boundsInRoot.topLeft
        ace.performTouchInput { swipe(center,destination-origin,380) }
        rule.runOnIdle { assertEquals(Command(Op.PLAY,id="m",seq=2,value="HA"),sent.single()) }
    }

    @Test fun largeHandCanBePagedFilteredAndPlayed() {
        val cards=List(24) { i -> UnoCard(i,UnoKind.NUMBER,UnoColor.entries[i%4],i%10) }
        table(GameKind.UNO,Scene("اونو",moves=listOf(Choice("20","برگ ۲۰")),hand=cards.map { "برگ "+it.id },colors=cards))
        start()
        rule.onNodeWithContentDescription("صفحهٔ بعد").performScrollTo().performClick()
        rule.onNodeWithContentDescription("برگ ۲۰").assertExists()
        rule.onNodeWithContentDescription("قرمز، ۶ کارت").performScrollTo().performClick()
        rule.onNodeWithContentDescription("صفحهٔ بعد").assertDoesNotExist()
        rule.onNodeWithContentDescription("برگ ۲۰").performScrollTo().performClick()
        rule.runOnIdle { assertTrue(sent.isEmpty()) }
        rule.onNodeWithContentDescription("برگ ۲۰").performClick()
        rule.runOnIdle { assertEquals("20",sent.single().value) }
    }

    @Test fun fourDiscardsWaitForConfirmationAndServerAcknowledgments() {
        val hand=Suit.entries.flatMap { suit -> Rank.entries.take(4).map { Card(suit,it) } }
        fun snapshot(n:Int) {
            val cards=hand.drop(n)
            table(GameKind.SHELEM,Scene("خواباندن ۴ برگ",cards.map { Choice(it.id,it.persianName) },
                cards=cards),seq=n+1)
        }
        snapshot(0)
        start()
        for(c in hand.take(4)) rule.onNodeWithContentDescription(c.persianName).performScrollTo().performClick()
        rule.runOnIdle { assertTrue(sent.isEmpty()) }
        tap("خواباندن ۴ کارت")
        repeat(4) { i ->
            rule.waitForIdle()
            rule.runOnIdle {
                assertEquals(i+1,sent.size)
                assertEquals(Command(Op.PLAY,id="m",seq=i+2,value=hand[i].id),sent.last())
                if(i<3) snapshot(i+1)
            }
        }
    }

    @Test fun bidStepperAndTrumpUseOnlyLegalCommands() {
        table(GameKind.SHELEM,Scene("خواندن",listOf(Choice("pass","پاس"),Choice("100","100"),Choice("105","105"))))
        start()
        rule.onNodeWithText("+").performScrollTo().performClick()
        tap("می‌بندم")
        rule.runOnIdle {
            assertEquals("105",sent.single().value)
            table(GameKind.SHELEM,Scene("انتخاب حکم",Suit.entries.map { Choice(it.name,it.persian) }),seq=2)
        }
        rule.onNodeWithText("خشت").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(Command(Op.PLAY,id="m",seq=3,value="DIAMONDS"),sent.last()) }
    }

    @Test fun backgammonBoardRetainsTheRollWhenNoMoveIsPossible() {
        val board=BgEngine(BgRules.STANDARD).createGame().copy(phase=BgPhase.ROLLING,turn=BgPlayer.BLACK)
        table(GameKind.BACKGAMMON,Scene("",bg=board,cube=BgMatchRules.newMatch(3),
            proof=RollProof("x","","",listOf(4,2))),turn=1)
        start()
        rule.onNodeWithContentDescription("تاس ۴").assertIsDisplayed()
        rule.onNodeWithContentDescription("تاس ۲").assertIsDisplayed()
    }
}
