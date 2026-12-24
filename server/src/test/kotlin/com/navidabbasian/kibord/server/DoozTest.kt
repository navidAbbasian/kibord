package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.*
import org.junit.Assert.*
import org.junit.Test
import java.sql.SQLException
import java.time.LocalDate
import java.util.UUID

class DoozTest {
    private var now = 0L
    private val store = MemoryDoozStore()
    private val game = DoozService(store, { now })
    private fun player(name: String, guest: Boolean = false) =
        DoozService.Seat(User(UUID.randomUUID(), name, name, guest)).also(game::open)
    private val a = player("ali")
    private val b = player("sara")
    private fun DoozService.Seat.send(request: DoozRequest) = game.command(this, request)
    private val DoozService.Seat.match get() = last!!.match!!
    private fun pair(ranked: Boolean = true): Pair<DoozService.Seat, DoozService.Seat> {
        a.send(DoozRequest.Queue(ranked))
        b.send(DoozRequest.Queue(ranked))
        return if (a.match.myMark == "X") a to b else b to a
    }
    private fun advance(ms: Long) { now += ms; game.tick() }

    @Test fun onlyAuthoritativeMovesCountAndReplayIsFriendly() {
        val (x, o) = pair()
        val id = x.match.id
        o.send(DoozRequest.Move(id, 1, 0))
        assertEquals(0, x.match.seq)
        x.send(DoozRequest.Move("stale", 1, 0))
        x.send(DoozRequest.Move(id, 1, 9))
        x.send(DoozRequest.Move(id, 2, 0))
        assertEquals(0, x.match.seq)
        x.send(DoozRequest.Move(id, 1, 0))
        o.send(DoozRequest.Move(id, 1, 4))
        o.send(DoozRequest.Move(id, 2, 0))
        assertEquals("X........", o.match.board)
        o.send(DoozRequest.Move(id, 2, 3))
        x.send(DoozRequest.Move(id, 3, 1))
        o.send(DoozRequest.Move(id, 4, 4))
        x.send(DoozRequest.Move(id, 5, 2))
        assertEquals("XXXOO....", o.match.board)
        assertEquals(DoozEnd.LINE, x.match.result!!.reason)
        assertEquals(20, x.match.result!!.delta)
        assertEquals(-20, o.match.result!!.delta)
        x.send(DoozRequest.Move(id, 5, 2))
        o.send(DoozRequest.Resign(id))
        assertEquals(DoozScore(1220, 1), store.score(x.id, 0))
        x.send(DoozRequest.Again(id))
        assertTrue(o.match.result!!.invited)
        o.send(DoozRequest.Again(id))
        assertNotEquals(id, x.match.id)
        assertEquals("O", x.match.myMark)
        assertFalse(x.match.ranked)
        x.send(DoozRequest.Resign(x.match.id))
        assertNull(x.match.result!!.delta)
        assertEquals(DoozScore(1220, 1), x.last!!.score)
    }

    @Test fun guestAndReservedRoomsNeverEnterRankedQueue() {
        val guest = player("guest", true)
        guest.send(DoozRequest.Queue(true))
        assertNotNull(guest.last!!.error)
        assertNull(guest.last!!.waiting)
        guest.send(DoozRequest.Host)
        val code = guest.last!!.waiting!!.room!!
        assertEquals(6, code.length)
        a.send(DoozRequest.Queue(true))
        b.send(DoozRequest.Queue(false))
        advance(31_000)
        assertNull(a.last!!.match)
        assertFalse(guest.last!!.waiting!!.botAvailable)
        b.send(DoozRequest.Cancel)
        b.send(DoozRequest.Join("xxxxxxx"))
        assertNotNull(b.last!!.error)
        b.send(DoozRequest.Join(code.lowercase()))
        assertEquals(b.match.id, guest.match.id)
        assertFalse(b.match.ranked)
        b.send(DoozRequest.Resign(b.match.id))
        guest.send(DoozRequest.Leave(b.match.id))
        assertFalse(b.match.result!!.canReplay)
        guest.send(DoozRequest.Ranks(false))
        assertNull(guest.last!!.table!!.mine)
        assertEquals(DoozScore(), b.last!!.score)
    }

    @Test fun botIsExplicitAndOnlyAfterThirtySeconds() {
        a.send(DoozRequest.Queue(true))
        advance(29_999)
        a.send(DoozRequest.Bot)
        assertNull(a.last!!.match)
        advance(1)
        assertTrue(a.last!!.waiting!!.botAvailable)
        a.send(DoozRequest.Bot)
        assertTrue(a.match.bot)
        assertFalse(a.match.ranked)
        a.send(DoozRequest.Move(a.match.id, 1, 4))
        assertEquals(2, a.match.seq)
        advance(30_000)
        assertNull(a.match.result)
        assertEquals(4, a.match.seq)
        assertEquals(20, a.match.seconds)
        assertEquals(DoozScore(), store.score(a.id, 0))
    }

    @Test fun reconnectRestoresBoardAndPausesClockButDoesNotReplenishGrace() {
        val (x, o) = pair()
        val id = x.match.id
        x.send(DoozRequest.Move(id, 1, 4))
        advance(23_000)
        game.close(o)
        advance(15_000)
        assertTrue(x.match.opponentOffline)
        assertEquals(45, x.match.seconds)
        val next = DoozService.Seat(o.user)
        game.open(next)
        assertEquals("....X....", next.match.board)
        assertEquals(7, next.match.seconds)
        game.close(o)
        assertFalse(x.match.opponentOffline)
        next.send(DoozRequest.Move(id, 2, 1))
        game.close(next)
        advance(44_999)
        assertNull(x.match.result)
        advance(1)
        assertEquals(DoozEnd.DISCONNECT, x.match.result!!.reason)
        game.open(DoozService.Seat(o.user))
        assertEquals(DoozScore(1180, 1), store.score(o.id, 0))
    }

    @Test fun deadlineIsEnforcedEvenBeforeNextTick() {
        val (x, o) = pair()
        now = 30_000
        x.send(DoozRequest.Move(x.match.id, 1, 3))
        assertNull(x.match.result)
        assertEquals(1, x.match.seq)
        advance(30_000)
        assertEquals(20,x.match.seconds)
        advance(20_000)
        advance(20_000)
        assertEquals(4,x.match.seq)
        advance(20_000)
        assertEquals(DoozEnd.TIME,x.match.result!!.reason)
        assertEquals(-20,x.match.result!!.delta)
        assertEquals(0,o.match.result!!.delta)
        assertEquals(DoozScore(),store.score(o.id,0))
    }

    @Test fun drawAndTenGameQualification() {
        val (x, o) = pair()
        listOf(0,1,2,4,3,5,7,6,8).forEachIndexed { i, cell ->
            (if (i % 2 == 0) x else o).send(DoozRequest.Move(x.match.id, i + 1, cell))
        }
        assertEquals(DoozEnd.DRAW, x.match.result!!.reason)
        assertEquals(0, x.match.result!!.delta)
        assertTrue(store.table(x.user, 0).rows.isEmpty())
        repeat(9) {
            val d = Duel(UUID.randomUUID(), x.user, o.user, true, season())
            store.start(d)
            store.finish(d, Outcome(".........", DoozEnd.RESIGN, "X"))
        }
        val table = store.table(o.user, 0)
        assertEquals(2, table.qualified)
        assertEquals(2, table.mine!!.position)
        assertEquals(10, table.mine!!.score.games)
    }

    @Test fun wideningHonorsBothPlayersAndStopsAt400() {
        val ratings = object : DoozStore by store {
            override fun score(id: UUID, season: Int) = DoozScore(if (id == a.id) 1200 else 1450)
        }
        val service = DoozService(ratings, { now })
        service.open(a)
        service.open(b)
        service.command(a, DoozRequest.Queue(true))
        now = 45_000
        service.tick()
        assertEquals(400, a.last!!.waiting!!.window)
        service.command(b, DoozRequest.Queue(true))
        now += 14_999
        service.tick()
        assertNull(a.last!!.match)
        now++
        service.tick()
        assertEquals(a.match.id, b.match.id)
    }

    @Test fun ambiguousCommitIsRetriedWithoutDoubleScoring() {
        var fail = true
        val flaky = object : DoozStore by store {
            override fun finish(duel: Duel, outcome: Outcome): Map<UUID, Int> {
                val changes = store.finish(duel, outcome)
                if (fail) { fail = false; throw SQLException("test") }
                return changes
            }
        }
        val service = DoozService(flaky, { now })
        listOf(a,b).forEach { service.open(it); service.command(it, DoozRequest.Queue(true)) }
        service.command(a, DoozRequest.Resign(a.match.id))
        assertNull(a.match.result)
        service.tick()
        assertEquals(-20, a.match.result!!.delta)
        assertEquals(DoozScore(1220, 1), b.last!!.score)
    }

    @Test fun eloAndSeasonBoundaries() {
        assertEquals(1220, DoozScore(1200,19).play(DoozScore(),1.0).elo)
        assertEquals(1212, DoozScore(1200,20).play(DoozScore(),1.0).elo)
        assertEquals(1808, DoozScore(1800,20).play(DoozScore(1800),1.0).elo)
        assertEquals(DoozScore(1350), DoozScore(1400,99).reset(1))
        assertEquals(season(LocalDate.of(2026,6,30)) + 1, season(LocalDate.of(2026,7,1)))
    }
}
