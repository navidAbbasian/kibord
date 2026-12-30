package com.navidabbasian.kibord.online.ui

import androidx.activity.ComponentActivity
import com.navidabbasian.kibord.games.backgammon.engine.*
import com.navidabbasian.kibord.games.ludo.engine.*
import com.navidabbasian.kibord.core.cards.*
import com.navidabbasian.kibord.games.uno.engine.*
import com.navidabbasian.kibord.games.khaj.*
import com.navidabbasian.kibord.games.hokm.engine.HokmPhase
import com.navidabbasian.kibord.games.hokm.engine.TrickCard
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

    private val players = listOf(Person("sara","سارا",avatar="fox"),Person("ali","علی",avatar="lion"),
        Person("nima","نیما",avatar="owl"))

    private val sample = listOf("HK","CA","H3","D7","SJ","SQ","H10","C6","C3","DA","H9","S7","S5","HA","SK","S9","D4")
        .map { requireNotNull(Card.parse(it)) }
    private fun hokm(h:HokmView, cards:List<Card>, moves:List<Choice>, seq:Int=1): GameView =
        GameView("m",GameKind.HOKM,false,players.take(h.seats.size),0,0,seq,30,
            Scene("حکم",moves,cards=cards,hokm=h))
    private fun show(match:GameView) {
        ui.value=ArenaUi(ArenaState(match=match),true)
    }

    @Test fun mordabadiFeltAndDropTargetStayFixedAsTheHandShrinks() {
        val desk=mutableStateOf(DeskState(CardGame.HOKM,0,listOf("سارا","علی","نیما"),listOf(17,17,17),0,
            sample.map { DeskCard(it) },emptySet(),false))
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                KiBordTheme { CardDesk(desk.value) {} }
            }
        }
        fun bounds(tag:String)=rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        val felt=bounds("card-table-felt")
        val drop=bounds("card-table-center")
        assertTrue(felt.height>felt.width)
        for(n in listOf(13,10,7,3,1,0)) {
            rule.runOnIdle {
                desk.value=desk.value.copy(hand=sample.take(n).map { DeskCard(it) },turn=n%3,
                    actions=if(n==3) listOf(DeskAction("test","انتخاب")) else emptyList())
            }
            assertEquals(felt,bounds("card-table-felt"))
            assertEquals(drop,bounds("card-table-center"))
        }
    }

    @Test fun draftShowsOnlyTheFirstAndRequiresAnExplicitDecision() {
        val h=HokmView(listOf(0,1),listOf(4,4),HokmPhase.DRAFT,0,null,listOf(0,0),listOf(0,0),
            emptyList(),emptyList(),emptyList(),emptyList(),emptyList(),false,DraftView(36))
        val hand=sample.take(4)
        show(hokm(h,hand,listOf(Choice("peek",""),Choice("skip",""))))
        start()
        tap("دیدن اولی")
        rule.runOnIdle {
            assertEquals("peek",sent.single().value)
            show(hokm(h.copy(draft=DraftView(36,sample[5])),hand,listOf(Choice("keep",""),Choice("skip","")),2))
        }
        rule.onNodeWithText("برداشتن اولی").assertExists()
        tap("رد اولی و گرفتن دومی")
        rule.runOnIdle { assertEquals("skip",sent.last().value) }
    }

    private val triple = HokmView(listOf(0,1,2),listOf(17,17,17),HokmPhase.COLLECTION,0,Suit.HEARTS,
        listOf(0,0,0),listOf(0,0,0),listOf(9,5,3),listOf(1,2,4),listOf(2,-2,0),emptyList(),emptyList(),false)
    @Test fun inspectActualHandAndReturnToDebtWithoutChoosing() {
        show(hokm(triple,sample,listOf(Choice("take/1/CLUBS","خاج",from=1))))
        start()
        rule.onNodeWithText("وصول از علی · ۲ طلب").assertExists()
        rule.onNodeWithText("دیدن دستم").performClick()
        rule.onNode(hasContentDescription(sample.first().persianName) and hasAnyAncestor(isDialog())).assertExists()
        rule.onNodeWithText("انتخاب خال").performClick()
        rule.onNodeWithText("دیدن دستم").assertExists()
        rule.runOnIdle { assertTrue(sent.isEmpty()) }
    }

    @Test fun trickCountIsReadOnlyAndEndBannerIsVisibleToAllSeats() {
        val cards=sample.take(3).mapIndexed { i,c -> TrickCard(i,c) }
        val game=hokm(triple.copy(phase=HokmPhase.PLAYING,trick=cards,tricks=listOf(1,0,0)),sample.drop(3),emptyList())
        val view=game.copy(breakMillis=2200,scene=game.scene.copy(played=sample.take(3),
            trickWinner=0,transition="جمع کردن دست"))
        show(view)
        start()
        rule.onNodeWithContentDescription("دست‌های تو · ۱").assertHasNoClickAction()
        for (seat in players.indices) {
            rule.runOnIdle { show(view.copy(seat=seat,breakMillis=0,result=Finish(listOf(0),"پایان بازی",null,0,emptyList(),true))) }
            rule.onNodeWithText("برنده").assertExists()
            rule.onAllNodesWithText("بازنده").assertCountEquals(2)
        }
        rule.runOnIdle { show(view.copy(breakMillis=0,result=Finish(emptyList(),"غیبت",0,0,emptyList(),false,1))) }
        rule.onNodeWithText("بازی بدون برنده تموم شد").assertExists()
        rule.onAllNodesWithText("بدون تغییر").assertCountEquals(2)
        rule.onNodeWithText("مساوی شد!").assertDoesNotExist()
    }

    @Test fun privateDutchMatchUsesChosenLength() {
        ui.value=ArenaUi(ArenaState(variantsEnabled=true),connected=true)
        start(true)
        tap("تخته‌نرد")
        tap("هلندی")
        rule.onNodeWithText("۵").performScrollTo().performClick()
        tap("ساخت اتاق و دعوت")
        rule.runOnIdle { assertEquals(Command(Op.HOST,GameKind.BACKGAMMON,variant=GameVariant.DUTCH,goal=5,turnSeconds=180),sent.single()) }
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

    @Test fun onlineUnoArrowMatchesTheNextChairBeforeAndAfterReverse() {
        val people=players+Person("reza","رضا")
        val cards=List(5) { UnoCard(it,UnoKind.NUMBER,UnoColor.entries[it%4],it+1) }
        fun snapshot(reverse:Boolean) {
            val top=if (reverse) UnoCard(21,UnoKind.REVERSE,UnoColor.RED) else UnoCard(20,UnoKind.NUMBER,UnoColor.RED,6)
            val scene=Scene(if (reverse) "رنگ قرمز ↺" else "رنگ قرمز ↻",
                table=people.indices.map { "${it+1} · 5 برگ" },colors=cards,top=top)
            show(GameView("m",GameKind.UNO,false,people,3,if (reverse) 2 else 0,if(reverse) 2 else 1,30,scene))
        }
        snapshot(false)
        start()
        val center=rule.onNodeWithTag("card-table-center").fetchSemanticsNode().boundsInRoot.center.x
        rule.onNodeWithContentDescription("گردش پادساعت‌گرد").assertIsDisplayed()
        assertTrue(rule.onNodeWithText("سارا").fetchSemanticsNode().boundsInRoot.center.x > center)
        rule.runOnIdle { snapshot(true) }
        rule.onNodeWithContentDescription("گردش ساعت‌گرد").assertIsDisplayed()
        assertTrue(rule.onNodeWithText("نیما").fetchSemanticsNode().boundsInRoot.center.x < center)
    }

    @Test fun forcedDrawDoesNotAskForInputAndOnlyTheRecipientSeesTheFaces() {
        val hand=List(6) { UnoCard(it,UnoKind.NUMBER,UnoColor.BLUE,it+1) }
        val hit=UnoPenalty(0,4)
        val scene=Scene("رنگ آبی ↻",colors=hand,top=UnoCard(21,UnoKind.WILD_DRAW_FOUR,null),
            table=listOf("1 · 6 برگ","2 · 2 برگ","3 · 4 برگ"),transition="پخش کارت‌های جریمه",
            unoScores=listOf(0,0,0),unoPenalty=hit)
        show(GameView("m",GameKind.UNO,false,players,0,1,2,30,scene,breakMillis=hit.pauseMillis))
        start()
        rule.onNodeWithTag("uno-penalty").assertIsDisplayed().assertTextContains("۴ کارت جریمه گرفتی")
        rule.onNodeWithText("قبول جریمه").assertDoesNotExist()
        rule.runOnIdle {
            assertTrue(sent.isEmpty())
            val before=DeskState(CardGame.UNO,0,players.map { it.name },listOf(2,2,5),2,
                hand.take(2).map { DeskCard(it) },emptySet(),false)
            val after=before.copy(hand=hand.map { DeskCard(it) },penalty=hit,turn=1,counts=listOf(6,2,4))
            val motion=DeskMotion()
            motion.middle=androidx.compose.ui.geometry.Rect(1f,1f,100f,100f)
            motion.update(before,after)
            assertEquals(after.hand.takeLast(4),motion.flights.map { it.card })
            assertTrue(motion.flights.zipWithNext().all { (a,b) -> a.wait < b.wait })
            assertTrue(motion.flights.all { it.wait+it.duration < hit.pauseMillis })
            motion.flights.clear()
            motion.update(before.copy(me=1),after.copy(me=1))
            assertEquals(4,motion.flights.size)
            assertTrue(motion.flights.all { it.card==null })
        }
    }

    @Test fun olderServerForcedPenaltyIsSubmittedOnce() {
        table(GameKind.UNO,Scene("اونو",moves=listOf(Choice("penaltyDraw","جریمه")),pendingDraw=2))
        start()
        rule.onNodeWithText("قبول جریمه").assertDoesNotExist()
        rule.runOnIdle { assertEquals(Command(Op.PLAY,id="m",seq=2,value="penaltyDraw"),sent.single()) }
    }

    @Test fun unoDeclarationRequiresNoTapEvenWithAnOlderServer() {
        table(GameKind.UNO,Scene("اونو",moves=listOf(Choice("call","اونو!"),Choice("penalty","جریمهٔ دو برگ")),
            table=listOf("1 · 1 برگ","2 · 2 برگ")))
        start()
        rule.onNodeWithText("اونو!").assertDoesNotExist()
        rule.onNodeWithText("جریمهٔ دو برگ").assertDoesNotExist()
        rule.onNodeWithText("دست تو  ",substring=true).assertDoesNotExist()
        rule.runOnIdle { assertEquals(Command(Op.PLAY,id="m",seq=2,value="call"),sent.single()) }
    }

    @Test fun sevenOpensOnlyOtherSeatsForSwap() {
        table(GameKind.UNO,Scene("اونو",moves=listOf(Choice("swap/1","تعویض",to=1)),
            table=listOf("1 · 3 برگ","2 · 2 برگ")))
        start()
        rule.onNodeWithText("نیما · ۲ کارت").assertDoesNotExist()
        rule.onNode(hasText("نیما") and hasAnyAncestor(isDialog())).performClick()
        rule.runOnIdle { assertEquals(Command(Op.PLAY,id="m",seq=2,value="swap/1"),sent.single()) }
    }

    @Test fun teamKhajOffersOnlyTwoOrFourSeatsAndSendsTheChosenSize() {
        ui.value=ArenaUi(ArenaState(extendedCards=true,variantsEnabled=true,teamKhaj=true),connected=true)
        start(true)
        tap("۷ خاج")
        rule.onNodeWithText("۳ نفر").assertDoesNotExist()
        tap("۴ نفر · تیمی")
        tap("ساخت اتاق و دعوت")
        rule.runOnIdle { assertEquals(Command(Op.HOST,GameKind.KHAJ,4),sent.single()) }
    }

    @Test fun teamKhajUsesTheRightPartnerAndTotalsFromBothSides() {
        val state=KhajRules.start(players=4)
        val people=players+Person("reza","رضا")
        val match=GameView("m",GameKind.KHAJ,false,people,2,2,48,30,
            Scene("خاج",khaj=state.view(),cards=state.hands[2]))
        show(match)
        start()
        for (seat in 2..3) {
            rule.runOnIdle { show(match.copy(seat=seat,scene=match.scene.copy(cards=state.hands[seat]))) }
            rule.onNodeWithText("یار تو "+people[seat-2].name,substring=true).assertExists()
            val tally=state.view().copy(points=listOf(8,12),scores=listOf(8,12),round=2)
            rule.runOnIdle { show(match.copy(seat=seat,breakMillis=7000,scene=Scene("خاج",khaj=tally))) }
            rule.onNodeWithText(if(seat==2) "+۸" else "+۱۲").assertExists()
            rule.runOnIdle { show(match.copy(seat=seat,result=Finish(listOf(0,2),"پایان بازی",null,0,emptyList(),true))) }
            rule.onAllNodesWithText("برنده").assertCountEquals(2)
            rule.onAllNodesWithText("بازنده").assertCountEquals(2)
        }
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
        rule.mainClock.advanceTimeBy(2600)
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
        rule.onAllNodesWithContentDescription("تاس ۵").assertCountEquals(2)
        rule.onNodeWithContentDescription("تاس ۵، مصرف‌شده").assertDoesNotExist()
        rule.onNodeWithText("تاس بریز").assertDoesNotExist()
    }

    @Test fun openingTieCanBeRolledAgainAndTheBoardShowsBothDice() {
        val board=BgEngine(BgRules.STANDARD).createGame()
            .copy(openingTie=true,openingDieWhite=2,openingDieBlack=2)
        table(GameKind.BACKGAMMON,Scene("",listOf(Choice("roll","تاس بریز")),bg=board,cube=BgMatchRules.newMatch(3)))
        start()
        rule.onAllNodesWithContentDescription("تاس ۲",useUnmergedTree=true).assertCountEquals(2)
        rule.onNodeWithText("تاس بریز").assertDoesNotExist()
        rule.onNodeWithContentDescription("پرتاب تاس تخته").performScrollTo().performClick()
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

    @Test fun unoHelpShowsTheSevenSpecialCardsWithTheirNamesAndEffects() {
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                KiBordTheme { com.navidabbasian.kibord.core.ui.components.GameHelpButton("uno") }
            }
        }
        rule.onNodeWithText("؟").performClick()
        rule.onNodeWithText("کارت‌های ویژهٔ اونو").assertIsDisplayed()
        for (i in 1..7) {
            rule.onNodeWithTag("uno-guide-$i").performScrollTo().assertIsDisplayed()
        }
        rule.onNodeWithContentDescription("کارت مثبت دو").assertExists()
        rule.onNodeWithText("فقط وقتی رنگ فعال رو نداری",substring=true).assertExists()
        rule.onNodeWithText("صفر · گردش دست‌ها").assertExists()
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
