package com.navidabbasian.kibord.games.backgammon

import com.navidabbasian.kibord.games.backgammon.engine.BgMatch
import com.navidabbasian.kibord.games.backgammon.engine.BgMatchRules
import com.navidabbasian.kibord.games.backgammon.engine.BgPhase
import com.navidabbasian.kibord.games.backgammon.engine.BgPlayer
import com.navidabbasian.kibord.games.backgammon.engine.BgRules
import com.navidabbasian.kibord.games.backgammon.engine.BgVariant
import com.navidabbasian.kibord.games.backgammon.net.BgRoomSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** منطق مشتق‌شده‌ی وضعیت رابط (نوبت من، جواب دوبل، سلامت اتصال، ساعت) */
class BgUiStateTest {

    private fun game(phase: BgPhase, turn: BgPlayer? = BgPlayer.WHITE) =
        stateOf(BgRules.of(BgVariant.STANDARD)).copy(phase = phase, turn = turn)

    private fun base(phase: BgPhase = BgPhase.ROLLING, turn: BgPlayer? = BgPlayer.WHITE) = BgUiState(
        stage = BgStage.Playing,
        variant = BgVariant.STANDARD,
        game = game(phase, turn),
        match = BgMatchRules.newMatch(3),
    )

    // ---------- هویت و نوبت ----------
    @Test fun localPlayAlwaysMyTurn() {
        val s = base(turn = BgPlayer.BLACK)
        assertFalse(s.isNetPlay)
        assertNull(s.myPlayer)
        assertTrue(s.isMyTurn)
    }

    @Test fun hostIsWhiteGuestIsBlack() {
        val host = base(turn = BgPlayer.WHITE).copy(netRole = BgNetRole.HOST)
        assertEquals(BgPlayer.WHITE, host.myPlayer)
        assertTrue(host.isMyTurn)
        val guest = base(turn = BgPlayer.WHITE).copy(netRole = BgNetRole.CLIENT)
        assertEquals(BgPlayer.BLACK, guest.myPlayer)
        assertFalse(guest.isMyTurn)
        assertTrue(guest.copy(game = game(BgPhase.ROLLING, BgPlayer.BLACK)).isMyTurn)
    }

    @Test fun noTurnMeansNotMyTurnInNetPlay() {
        assertFalse(base(turn = null).copy(netRole = BgNetRole.HOST).isMyTurn)
    }

    @Test fun displayNames() {
        assertEquals("بازیکن ۱", base().displayName(BgPlayer.WHITE))
        assertEquals("بازیکن ۲", base().displayName(BgPlayer.BLACK))
        val net = base().copy(netRole = BgNetRole.HOST, room = BgRoomSnapshot(hostName = "علی", guestName = ""))
        assertEquals("علی", net.displayName(BgPlayer.WHITE))
        assertEquals("حریف", net.displayName(BgPlayer.BLACK))
        assertEquals("میزبان", net.copy(room = BgRoomSnapshot()).displayName(BgPlayer.WHITE))
    }

    // ---------- مکعب دوبل ----------
    @Test fun irani_hasNoCube() {
        val s = base().copy(variant = BgVariant.IRANI)
        assertFalse(s.cubeAllowed)
        assertFalse(s.canOfferDouble)
        assertTrue(s.touchMoveActive)
    }

    @Test fun canDoubleOnlyBeforeRollingAndOnMyTurn() {
        assertTrue(base(BgPhase.ROLLING).canOfferDouble)
        assertFalse(base(BgPhase.MOVING).canOfferDouble)
        val guestWaiting = base(BgPhase.ROLLING, BgPlayer.WHITE).copy(netRole = BgNetRole.CLIENT)
        assertFalse(guestWaiting.canOfferDouble)
    }

    @Test fun crawfordGameBlocksDouble() {
        val s = base().copy(match = BgMatchRules.newMatch(3).copy(crawford = true))
        assertFalse(s.canOfferDouble)
    }

    @Test fun onlyOpponentMustAnswerDoubleInNetPlay() {
        val offered = BgMatchRules.offerDouble(BgMatchRules.newMatch(3), BgPlayer.WHITE)
        val host = base().copy(netRole = BgNetRole.HOST, match = offered)
        val guest = base().copy(netRole = BgNetRole.CLIENT, match = offered)
        assertFalse("offerer waits", host.mustAnswerDouble)
        assertTrue("opponent answers", guest.mustAnswerDouble)
        assertTrue("local hot-seat always answers", base().copy(match = offered).mustAnswerDouble)
        assertFalse(base().mustAnswerDouble)
    }

    // ---------- پایان دست و مسابقه ----------
    @Test fun finishedGameContinuesOrEndsMatch() {
        val finished = base(BgPhase.FINISHED)
        assertTrue(finished.gameOverMatchContinues)
        assertFalse(finished.matchOver)
        val won = finished.copy(match = finished.match.copy(scoreWhite = 3))
        assertFalse(won.gameOverMatchContinues)
        assertTrue(won.matchOver)
        assertFalse(base().gameOverMatchContinues)
    }

    // ---------- سلامت اتصال و ساعت ----------
    @Test fun roomHealthByRole() {
        assertTrue(base().roomHealthy)
        val host = base().copy(netRole = BgNetRole.HOST)
        assertFalse(host.roomHealthy)
        assertTrue(host.copy(room = BgRoomSnapshot(guestConnected = true)).roomHealthy)
        val guest = base().copy(netRole = BgNetRole.CLIENT)
        assertTrue(guest.roomHealthy)
        assertFalse(guest.copy(lostConnection = true).roomHealthy)
        assertFalse(guest.copy(hostAway = true).roomHealthy)
    }

    private fun clocked(runner: BgPlayer? = BgPlayer.WHITE, phase: BgPhase = BgPhase.MOVING): BgUiState {
        val m = BgMatchRules.setClockRunning(BgMatchRules.newMatch(1, clockTotalMs = 60_000), runner)
        return base(phase).copy(match = m, clockStampMs = 1_000)
    }

    @Test fun clocksTickOnlyWhileGameIsLive() {
        assertTrue(clocked().clocksTicking)
        assertFalse("no runner", clocked(runner = null).clocksTicking)
        assertFalse("opening roll", clocked(phase = BgPhase.OPENING_ROLL).clocksTicking)
        assertFalse("finished", clocked(phase = BgPhase.FINISHED).clocksTicking)
        assertFalse("not playing stage", clocked().copy(stage = BgStage.ModeSelect).clocksTicking)
        assertFalse("no clocks", base().clocksTicking)
    }

    @Test fun clocksFreezeWhenConnectionUnhealthy() {
        val s = clocked().copy(netRole = BgNetRole.HOST) // مهمان وصل نیست
        assertFalse(s.clocksTicking)
        assertEquals(s.match.clock(BgPlayer.WHITE), s.clockRemaining(BgPlayer.WHITE, nowMs = 10_000))
    }

    @Test fun remainingClockDropsOnlyForRunnerAndNeverBelowZero() {
        val s = clocked()
        val full = s.match.clock(BgPlayer.WHITE)
        assertEquals(full - 5_000, s.clockRemaining(BgPlayer.WHITE, nowMs = 6_000))
        assertEquals(s.match.clock(BgPlayer.BLACK), s.clockRemaining(BgPlayer.BLACK, nowMs = 6_000))
        assertEquals(0L, s.clockRemaining(BgPlayer.WHITE, nowMs = 10_000_000))
    }

    @Test fun matchWinnerAndAway() {
        val m = BgMatch(length = 5, scoreWhite = 3, scoreBlack = 5)
        assertEquals(BgPlayer.BLACK, m.matchWinner)
        assertEquals(2, m.away(BgPlayer.WHITE))
        assertEquals(0, m.away(BgPlayer.BLACK))
    }
}
