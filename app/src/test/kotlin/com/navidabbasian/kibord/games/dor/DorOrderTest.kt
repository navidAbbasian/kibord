package com.navidabbasian.kibord.games.dor

import com.navidabbasian.kibord.games.dor.model.DorTeam
import com.navidabbasian.kibord.games.dor.model.circularSeatOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DorOrderTest {
    private fun team(id: Int, vararg p: String) = DorTeam(id = id, players = p.toList(), remainingTimeMillis = 1000)

    @Test fun teammatesNeverSitNextToEachOther() {
        val seats = circularSeatOrder(listOf(team(0, "a1", "a2"), team(1, "b1", "b2"), team(2, "c1", "c2")))
        assertEquals(listOf("a1", "b1", "c1", "a2", "b2", "c2"), seats.map { it.name })
        for (i in seats.indices) {
            assertTrue(seats[i].teamIndex != seats[(i + 1) % seats.size].teamIndex)
        }
    }

    @Test fun teamIndexMatchesTheOwningTeam() {
        val seats = circularSeatOrder(listOf(team(0, "a1"), team(1, "b1", "b2")))
        assertEquals(listOf("a1" to 0, "b1" to 1, "b2" to 1), seats.map { it.name to it.teamIndex })
    }

    @Test fun emptyInputGivesEmptyRing() {
        assertTrue(circularSeatOrder(emptyList()).isEmpty())
    }
}
