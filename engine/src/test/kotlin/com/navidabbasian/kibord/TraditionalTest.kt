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
                val before=g.turn
                if(steps==1) {
                    g.place(100)
                    assertEquals(1,g.penalties[before])
                } else g.place(choices.first())
                assertEquals(52*g.decks,g.center.sum()+g.shown.indices.sumOf { g.size(it) })
            }
            assertNotNull("seats=$n seed=$seed",g.winner)
            assertEquals(0,g.size(g.winner!!))
        }
    }
}
