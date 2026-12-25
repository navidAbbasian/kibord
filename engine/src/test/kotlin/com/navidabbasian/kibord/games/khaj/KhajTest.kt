package com.navidabbasian.kibord.games.khaj

import com.navidabbasian.kibord.core.cards.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class KhajTest {
    private fun cards(ids: String) = ids.split(" ").map { requireNotNull(Card.parse(it)) }
    private fun card(id: String) = cards(id).single()
    private fun choices(id: String, table: String) = KhajRules.choices(card(id),cards(table))

    @Test fun allCapturesAndNoFaceCardMixing() {
        assertEquals(setOf(cards("C2 S4"),cards("H6"),cards("DA D5")),
            choices("C5","C2 S4 H6 DA D5 DK").toSet())
        assertEquals(listOf(cards("H10")),choices("CA","H10 CJ SQ SK"))
        assertEquals(listOf(cards("H10 CA CJ")),choices("HJ","H10 CA CJ SQ SK"))
        assertEquals(listOf(cards("SQ"),cards("HQ")),choices("DQ","SQ HQ SK"))
        assertEquals(listOf(emptyList<Card>()),choices("DK","SQ SA"))
    }

    @Test fun invalidCapturesRejectedAndSurExceptions() {
        val state = KhajRules.start().copy(table=cards("H10"),hands=listOf(cards("CA CJ"),cards("SQ")))
        fun play(id: String, take: String) = KhajRules.play(state,card(id),cards(take))
        assertTrue(runCatching { play("CA","H10 H10") }.isFailure)
        assertTrue(runCatching { play("CA","S10") }.isFailure)
        assertTrue(runCatching { play("SQ","H10") }.isFailure)
        assertTrue(runCatching { KhajRules.play(state,card("CA"),emptyList()) }.isFailure)
        assertTrue(play("CA","H10").sur)
        assertFalse(play("CJ","H10").sur)
        assertFalse(KhajRules.play(state.copy(stock=emptyList()),card("CA"),cards("H10")).sur)
    }

    @Test fun dealsKeepSursVisibleAndClubsHiddenUntilScoring() {
        for (size in listOf(2,4)) {
            val rng = Random(size)
            var game = KhajRules.start(rng,size).copy(surs=listOf(1,2))
            repeat(48) { move ->
                val view = game.view()
                assertEquals(1 + move / (4 * size),view.dealNumber)
                assertEquals(12 / size,view.totalDeals)
                assertEquals(game.surs,view.surs)
                assertEquals(listOf(0,0),view.clubs)
                val (card,take) = KhajRules.bot(game)
                game = KhajRules.play(game,card,take,rng)
                if (view.dealNumber == view.totalDeals) assertFalse(game.sur)
            }
            assertEquals(13,game.view().clubs.sum())
            assertEquals(game.lastPlay!!.surs,game.view().summary.map { it.surs / 5 })
        }
    }

    @Test fun pointsAndLastTaker() {
        assertEquals(20,KhajRules.score(Deck.full(),0))
        assertEquals(17,KhajRules.score(cards("C2 D10 CA SJ"),2))
        val last = KhajState(listOf(cards("SK"),emptyList()),cards("D10 C2"),emptyList(),0,
            lastTaker=1,scores=listOf(0,60))
        val result = KhajRules.play(last,card("SK"),emptyList())
        assertEquals(1,result.winner)
        assertEquals(listOf(0,65),result.scores)
    }

    @Test fun oppositeSeatsPoolCapturesBeforeScoring() {
        assertTrue(runCatching { KhajRules.start(players=3) }.isFailure)
        var pooledBonus = false
        repeat(20) { seed ->
            val rng=Random(seed)
            var game=KhajRules.start(rng,4)
            while(game.winner==null) {
                val previous=game.scores
                val first=(game.round-1)%4
                assertTrue(game.round<=8)
                repeat(48) { n ->
                    assertEquals((first+n)%4,game.turn)
                    assertEquals(32-16*(n/16),game.stock.size)
                    if(n%16==0) assertEquals(listOf(4,4,4,4),game.hands.map { it.size })
                    val deck=game.hands.flatten()+game.table+game.piles.flatten()+game.stock
                    assertEquals(52,deck.size)
                    assertEquals(52,deck.distinct().size)
                    val (card,take)=KhajRules.bot(game)
                    game=KhajRules.play(game,card,take,rng)
                }
                assertEquals(52,game.captures.flatMap { it.cards }.distinct().size)
                for(side in 0..1) {
                    val taken=game.captures.filter { it.seat%2==side }
                    val cards=taken.flatMap { it.cards }
                    val surs=game.lastPlay!!.surs[side]
                    assertEquals(KhajRules.score(cards,surs),game.points[side])
                    assertEquals(previous[side]+game.points[side],game.scores[side])
                    if(game.summary[side].clubs==7 && taken.groupBy { it.seat }.values.all { pile ->
                        pile.flatMap { it.cards }.count { it.suit==Suit.CLUBS } < 7
                    }) pooledBonus=true
                }
            }
            assertEquals(game.scores.indexOf(game.scores.max()),game.winner)
        }
        assertTrue(pooledBonus)
    }

    @Test fun completeGamesConserveCardsAndAlternateFirstSeat() {
        repeat(30) { seed ->
            val rng = Random(seed)
            var game = KhajRules.start(rng)
            var moves = 0
            while (game.winner == null) {
                val deck = game.hands.flatten() + game.stock + game.table + game.piles.flatten()
                assertEquals(52,deck.size)
                assertEquals(52,deck.distinct().size)
                if (game.stock.size == 40 && game.hands.all { it.size == 4 }) {
                    assertTrue(game.table.none { it.rank == Rank.JACK })
                    assertEquals((game.round-1)%2,game.turn)
                }
                val (card, take) = KhajRules.bot(game)
                game = KhajRules.play(game,card,take,rng)
                assertTrue(++moves <= 336)
            }
            assertTrue(game.scores.max() >= KhajRules.TARGET)
            assertEquals(52,game.piles.flatten().distinct().size)
        }
    }
}
