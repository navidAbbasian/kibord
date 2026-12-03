package com.navidabbasian.kibord.core

import com.navidabbasian.kibord.core.cards.Card
import com.navidabbasian.kibord.core.cards.Deck
import com.navidabbasian.kibord.core.cards.Rank
import com.navidabbasian.kibord.core.cards.Suit
import com.navidabbasian.kibord.core.cards.legalPlays
import com.navidabbasian.kibord.core.cards.sortedForHand
import com.navidabbasian.kibord.core.cards.trickWinnerIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CardsTest {
    private fun c(s: Suit, r: Rank) = Card(s, r)

    @Test fun fullDeckHas52UniqueCards() {
        val d = Deck.full()
        assertEquals(52, d.size)
        assertEquals(52, d.toSet().size)
    }

    @Test fun shuffleIsDeterministicPerSeedAndKeepsCards() {
        assertEquals(Deck.shuffled(Random(7)), Deck.shuffled(Random(7)))
        assertEquals(Deck.full().toSet(), Deck.shuffled(Random(3)).toSet())
    }

    @Test fun shuffledWithoutRemovesExcluded() {
        val ex = listOf(c(Suit.DIAMONDS, Rank.TWO), c(Suit.CLUBS, Rank.ACE))
        val d = Deck.shuffledWithout(ex, Random(1))
        assertEquals(50, d.size)
        assertTrue(d.none { it in ex })
    }

    @Test fun idsRoundTripForEveryCard() {
        Deck.full().forEach { assertEquals(it, Card.parse(it.id)) }
    }

    @Test fun idsAreUnique() {
        assertEquals(52, Deck.full().map { it.id }.toSet().size)
    }

    @Test fun parseRejectsGarbage() {
        assertNull(Card.parse(""))
        assertNull(Card.parse("S"))
        assertNull(Card.parse("X5"))
        assertNull(Card.parse("S99"))
    }

    @Test fun trumpBeatsLeadSuit() {
        val trick = listOf(c(Suit.SPADES, Rank.ACE), c(Suit.HEARTS, Rank.TWO), c(Suit.SPADES, Rank.KING))
        assertEquals(1, trickWinnerIndex(trick, Suit.HEARTS))
    }

    @Test fun highestTrumpWins() {
        val trick = listOf(c(Suit.SPADES, Rank.ACE), c(Suit.HEARTS, Rank.TWO), c(Suit.HEARTS, Rank.NINE))
        assertEquals(2, trickWinnerIndex(trick, Suit.HEARTS))
    }

    @Test fun highestLeadSuitWinsWithoutTrump() {
        val trick = listOf(c(Suit.SPADES, Rank.TEN), c(Suit.CLUBS, Rank.ACE), c(Suit.SPADES, Rank.JACK))
        assertEquals(2, trickWinnerIndex(trick, Suit.HEARTS))
        assertEquals(2, trickWinnerIndex(trick, null))
    }

    @Test fun offSuitNeverWinsAndLeaderKeepsTie() {
        val trick = listOf(c(Suit.SPADES, Rank.TWO), c(Suit.CLUBS, Rank.ACE), c(Suit.DIAMONDS, Rank.ACE))
        assertEquals(0, trickWinnerIndex(trick, Suit.HEARTS))
    }

    @Test fun legalPlaysFollowSuitOtherwiseAnything() {
        val hand = listOf(c(Suit.SPADES, Rank.TWO), c(Suit.HEARTS, Rank.FIVE), c(Suit.SPADES, Rank.NINE))
        assertEquals(hand, legalPlays(hand, emptyList()))
        assertEquals(
            listOf(c(Suit.SPADES, Rank.TWO), c(Suit.SPADES, Rank.NINE)),
            legalPlays(hand, listOf(c(Suit.SPADES, Rank.ACE))),
        )
        assertEquals(hand, legalPlays(hand, listOf(c(Suit.CLUBS, Rank.ACE))))
    }

    @Test fun handSortPutsTrumpFirstAndHighToLow() {
        val hand = listOf(c(Suit.SPADES, Rank.TWO), c(Suit.CLUBS, Rank.KING), c(Suit.CLUBS, Rank.ACE), c(Suit.HEARTS, Rank.FIVE))
        val sorted = hand.sortedForHand(Suit.CLUBS)
        assertEquals(listOf(c(Suit.CLUBS, Rank.ACE), c(Suit.CLUBS, Rank.KING)), sorted.take(2))
        assertEquals(Suit.SPADES, sorted[2].suit)
    }
}
