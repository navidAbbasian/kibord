package com.navidabbasian.kibord.games.uno

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.navidabbasian.kibord.core.cards.*
import com.navidabbasian.kibord.games.hokm.engine.HokmVariant
import com.navidabbasian.kibord.games.khaj.KhajRules
import com.navidabbasian.kibord.games.shelem.engine.ShelemRules
import com.navidabbasian.kibord.games.uno.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class CardTableDirectionTest {
    private fun desk(kind: CardGame, size: Int, me: Int, step: Int = 1) = DeskState(
        kind,me,List(size) { "p$it" },List(size) { 3 },me,emptyList(),emptySet(),true,direction=step
    )

    @Test fun reverseAndSeatOrderAgreeForEveryViewpoint() {
        for (size in 2..4) for (me in 0 until size) for (step in listOf(1,-1)) {
            val reverse = UnoCard(100,UnoKind.REVERSE,UnoColor.RED)
            val state = UnoState(UnoSettings(players=size),List(size) { i ->
                listOf(UnoCard(i,UnoKind.NUMBER,UnoColor.RED,3)) + if (i==me) listOf(reverse) else emptyList()
            }, emptyList(),listOf(UnoCard(101,UnoKind.NUMBER,UnoColor.RED,5)),
                UnoColor.RED,me,direction=step,totals=List(size) { 0 })
            val table = desk(CardGame.UNO,size,me,step)
            val after = UnoEngine.playCard(state,me,reverse)
            val flipped = table.copy(direction=after.direction)
            assertNotEquals(table.clockwise,flipped.clockwise)
            if (size==2) {
                assertEquals(2,table.side(state.nextSeat(me)))
                assertEquals(me,after.turn)
            } else {
                assertEquals(if (table.clockwise) 3 else 1,table.side(state.nextSeat(me)))
                assertEquals(if (flipped.clockwise) 3 else 1,flipped.side(after.turn))
            }
        }
    }

    @Test fun hokmShelemAndKhajPassToTheSamePhysicalSide() {
        for (variant in HokmVariant.entries) for (me in 0 until variant.playerCount) {
            val table=desk(CardGame.HOKM,variant.playerCount,me)
            assertEquals(if (variant.playerCount==2) 2 else 1,table.side(variant.nextSeat(me)))
        }
        for (me in 0..3) assertEquals(1,desk(CardGame.SHELEM,4,me).side(ShelemRules.nextSeat(me)))
        for (size in listOf(2,4)) {
            var game = KhajRules.start(Random(1),size)
            repeat(size) {
                val table = desk(CardGame.KHAJ,size,game.turn)
                val (card,take) = KhajRules.bot(game)
                game = KhajRules.play(game,card,take)
                assertEquals(if (size==2) 2 else 1,table.side(game.turn))
            }
        }
    }

    @Test fun passingHandsFlyBetweenChairsWithoutDrawingFromTheDeck() {
        val positions = listOf(Offset(50f,90f),Offset(90f,50f),Offset(50f,10f),Offset(10f,50f))
        for (me in 0..3) for (step in listOf(1,-1)) {
            val old=desk(CardGame.UNO,4,me,step)
            val motion=DeskMotion()
            motion.middle=Rect(40f,40f,60f,60f)
            for (i in 0..3) motion.chairs[i]=positions[old.side(i)]
            val moves=List(4) { it to (it+step).mod(4) }
            val next=old.copy(handAnim=UnoHandAnim(1,moves),counts=listOf(1,4,2,4))
            motion.update(old,next)
            motion.update(next,next)
            assertEquals(4,motion.flights.size)
            for (i in positions.indices) {
                val flight=motion.flights.single { it.from==positions[i] }
                assertEquals(positions[(i+step).mod(4)],flight.to)
                assertNull(flight.card)
            }
        }
    }
}
