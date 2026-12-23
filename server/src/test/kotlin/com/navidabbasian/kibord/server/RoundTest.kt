package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.*
import org.junit.Assert.*
import org.junit.Test

class RoundTest {
    private fun simulate(game: GameKind, seats: Int) {
        val session = round(game, List(seats) { "p$it" })
        var n = 0
        while (session.winners == null) {
            val seat = session.turn
            val scene = session.view(seat)
            assertTrue("$game $n", ++n <= 5000 && scene.moves.isNotEmpty())
            val spectator = session.view((seat + 1) % seats)
            assertTrue(spectator.moves.isEmpty())
            if (game.teams) assertTrue(scene.hand.intersect(spectator.hand.toSet()).isEmpty())
            if (game == GameKind.BACKGAMMON) {
                assertEquals(scene.bg, spectator.bg)
                assertEquals(scene.cube, spectator.cube)
            }
            session.stepBot()
            if (scene.moves.any { it.key == "roll" }) {
                val proof = session.view(seat).proof!!
                assertTrue(FairRoll.verify(scene.commitment!!, proof))
                assertFalse(FairRoll.verify(scene.commitment!!, proof.copy(nonce = "0".repeat(48)), proof.nonce))
            }
        }
        assertTrue(session.winners!!.all { it in 0 until seats })
        if (game.teams) assertEquals(2, session.winners!!.size)
        for (seat in 0 until seats) assertTrue(session.view(seat).moves.isEmpty())
    }

    @Test fun twentyMatches() = repeat(20) { simulate(GameKind.BACKGAMMON, 2) }
    @Test fun colors() { for (n in 2..4) repeat(4) { simulate(GameKind.UNO, n) } }
    @Test fun ludo() { for (n in 2..4) simulate(GameKind.LUDO, n) }
    @Test fun hokm() = repeat(3) { simulate(GameKind.HOKM, 4) }
    @Test fun shelem() = repeat(3) { simulate(GameKind.SHELEM, 4) }

    @Test fun cubeAndTamper() {
        val s = BackgammonRound()
        assertTrue(runCatching { s.act(1,"roll", FairRoll.nonce()) }.isFailure)
        while (s.view(s.turn).moves.none { it.key == "double" }) s.stepBot()
        val p = s.turn
        s.act(p,"double")
        assertNotEquals(p, s.turn)
        s.act(s.turn,"take")
        assertEquals(2,s.view(p).cube!!.cubeValue)
        assertEquals(p,s.turn)
    }

    @Test fun party() {
        for (kind in GameKind.entries.filter { it.party }) {
            val g = round(kind, List(5) { "p$it" })
            var steps = 0
            while (g.winners == null) {
                check(++steps < 500)
                val scene = g.view(g.turn)
                val key = scene.moves.first().key
                g.act(g.turn, key, if (key == "submit") "|||||" else "بزرگ")
            }
        }
    }
}
