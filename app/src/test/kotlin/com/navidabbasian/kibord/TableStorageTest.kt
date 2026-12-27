package com.navidabbasian.kibord

import com.navidabbasian.kibord.core.cards.*
import com.navidabbasian.kibord.games.khaj.*
import com.navidabbasian.kibord.games.uno.*
import com.navidabbasian.kibord.games.uno.engine.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class TableStorageTest {
    private val format=Json { encodeDefaults=true }
    @Test fun preserveDrawAndNextDeck() {
        val table=PenaltyTable(10,3,2)
        table.draw()
        val codec=PenaltyTable.serializer()
        val saved=format.encodeToString(codec,table)
        val restored=format.decodeFromString(codec,saved)
        assertEquals(saved,format.encodeToString(codec,restored))
        for(t in listOf(table,restored)) {
            t.place(t.destinations().first())
            t.finishTurn()
            t.draw()
        }
        assertEquals(table.drawn,restored.drawn)
        assertEquals(table.turn,restored.turn)
    }
    @Test fun restoreHiddenHands() {
        val table=WickedSeven(5)
        repeat(5) { table.auto() }
        val codec=WickedSeven.serializer()
        val saved=format.encodeToString(codec,table)
        assertEquals(saved,format.encodeToString(codec,format.decodeFromString(codec,saved)))
        val khaj=KhajRules.start(players=4)
        assertEquals(khaj,format.decodeFromString(KhajState.serializer(),format.encodeToString(KhajState.serializer(),khaj)))
    }
    @Test fun transientBotAndDealFlagsReset() {
        val state=UnoUiState(stage=UnoStage.Playing,game=UnoEngine.newMatch(UnoSettings(),kotlin.random.Random(1)),dealing=true,thinkingSeat=1)
        val restored=format.decodeFromString(UnoUiState.serializer(),format.encodeToString(UnoUiState.serializer(),state))
        assertEquals(state.game,restored.game)
        assertFalse(restored.dealing)
        assertNull(restored.thinkingSeat)
    }
}
