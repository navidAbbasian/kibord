package com.navidabbasian.kibord

import com.navidabbasian.kibord.core.cards.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class TraditionalTest {
    @Test fun sevenHandlesSpecialCardsAndEnds() {
        for(n in 2..6) repeat(20) { seed ->
            val g=WickedSeven(n,Random(seed))
            var steps=0
            while(g.winner==null && steps++<2000) {
                val player=g.turn
                val direction=g.step
                val debt=g.debt
                val played=g.hands[player].firstOrNull(g::legal)
                g.auto()
                if(g.winner==null && played!=null) {
                    if(played.rank==Rank.SEVEN) assertEquals(debt+2,g.debt)
                    if(played.rank==Rank.EIGHT) assertEquals(player,g.turn)
                    if(played.rank==Rank.TEN) assertEquals(-direction,g.step)
                    if(played.rank==Rank.ACE) assertEquals((player+2*direction).mod(n),g.turn)
                }
            }
            assertNotNull("seats=$n seed=$seed",g.winner)
        }
    }

    @Test fun manualPlacementNeedsAMajorityAndOnlyTwoTurnsAreOpen() {
        val g=PenaltyTable(4,rng=Random(81))
        g.draw()
        val card=g.drawn!!
        val wrong=(0..3).first { it !in g.destinations() }
        g.place(wrong)
        assertEquals(card,g.shown[wrong].last())
        assertEquals(0,g.penalties.sum())
        assertTrue(runCatching { g.draw() }.isFailure)
        g.finishTurn()
        g.draw()
        val inFlight=g.drawn
        assertTrue(runCatching { g.requestFine(0,0) }.isFailure)
        g.requestFine(1,0)
        assertTrue(runCatching { g.place(1) }.isFailure)
        assertTrue(runCatching { g.vote(0,0,true) }.isFailure)
        g.vote(1,0,true)
        assertEquals(0,g.penalties.sum())
        assertTrue(runCatching { g.vote(1,0,true) }.isFailure)
        g.vote(2,0,true)
        assertEquals(1,g.penalties[0])
        assertEquals(3,g.motion!!.payers.size)
        assertEquals(inFlight,g.drawn)
        assertEquals(52,(0..3).sumOf { g.size(it) }+1)
        assertTrue(runCatching { g.requestFine(1,0) }.isFailure)
        g.requestFine(0,1)
        g.vote(0,1,false)
        g.vote(2,1,false)
        assertNull(g.ballot)
        assertEquals(0,g.penalties[1])
        g.place(1)
        g.finishTurn()
        assertTrue(runCatching { g.requestFine(2,0) }.isFailure)
    }

    @Test fun penaltyConservesEveryPackAndEnforcesPriority() {
        for(n in 2..10) repeat(20) { seed ->
            val g=PenaltyTable(n,rng=Random(seed))
            var steps=0
            while(g.winner==null && steps++<3000) {
                g.draw()
                val c=g.drawn!!
                val rank=if(c.rank==Rank.ACE) 1 else c.rank.order
                val choices=g.destinations()
                if(g.center.indices.any { it%4==c.suit.ordinal && g.center[it]==rank-1 })
                    assertTrue(choices.all { it<0 })
                g.place(choices.first())
                g.finishTurn()
                assertEquals(52*g.decks,g.center.sum()+g.shown.indices.sumOf { g.size(it) })
            }
            assertNotNull("seats=$n seed=$seed",g.winner)
            assertEquals(0,g.size(g.winner!!))
        }
    }
}
