package com.navidabbasian.kibord.online.ui

import com.navidabbasian.kibord.protocol.Person
import org.junit.Assert.*
import org.junit.Test

class VictoryTest {
    private val players = listOf("نوا","سام","آوا","رضا").mapIndexed { i,name -> Person("id$i",name) }

    @Test fun onlyWinnersCanShareAndBothPartnersAppear() {
        assertEquals(listOf("نوا"), victoryNames(players.take(2),0,listOf(0),null))
        for (seat in listOf(1,3)) {
            assertEquals(listOf("سام","رضا"), victoryNames(players,seat,listOf(1,3),null))
        }
        assertTrue(victoryNames(players,0,listOf(1,3),null).isEmpty())
    }

    @Test fun noVictoryForDrawOrInactivity() {
        assertTrue(victoryNames(players,0,emptyList(),null).isEmpty())
        assertTrue(victoryNames(players,0,listOf(0,2),1).isEmpty())
    }
}
