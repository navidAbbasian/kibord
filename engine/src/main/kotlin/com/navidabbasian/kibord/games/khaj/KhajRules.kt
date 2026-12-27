package com.navidabbasian.kibord.games.khaj

import com.navidabbasian.kibord.core.cards.*
import kotlinx.serialization.Serializable
import kotlin.random.Random

/** Public information only. Each player receives their own hand separately. */
@Serializable
data class KhajView(
    val table: List<Card>, val counts: List<Int>, val stock: Int, val scores: List<Int>,
    val clubs: List<Int>, val surs: List<Int>, val round: Int, val last: Card?,
    val taken: List<Card>, val sur: Boolean, val points: List<Int>,
    val summary: List<KhajTally> = emptyList(),
) {
    val totalDeals get() = if (counts.size == 4) 3 else 6
    val dealNumber get() = (totalDeals - stock / (if (counts.size == 4) 16 else 8)).coerceIn(1,totalDeals)
}

@Serializable
data class KhajTally(val cards: Int, val clubs: Int, val surs: Int) {
    val total get() = cards + clubs + surs
}

@Serializable
data class KhajCapture(val seat: Int, val cards: List<Card>)

@Serializable
data class KhajState(
    val hands: List<List<Card>>, val table: List<Card>, val stock: List<Card>, val turn: Int,
    val piles: List<List<Card>> = listOf(emptyList(), emptyList()),
    val surs: List<Int> = listOf(0, 0), val scores: List<Int> = listOf(0, 0),
    val round: Int = 1, val lastTaker: Int? = null, val winner: Int? = null,
    val last: Card? = null, val taken: List<Card> = emptyList(),
    val sur: Boolean = false, val points: List<Int> = emptyList(),
    val summary: List<KhajTally> = emptyList(),
    val captures: List<KhajCapture> = emptyList(),
    val lastPlay: KhajView? = null,
) {
    fun view() = KhajView(table, hands.map { it.size }, stock.size, scores,
        // Never expose running club totals. After a redeal the live piles are already empty.
        if (points.isEmpty()) listOf(0,0) else List(2) { side ->
            captures.filter { it.seat % 2 == side }.sumOf { capture ->
                capture.cards.count { it.suit == Suit.CLUBS }
            }
        }, surs, round, last, taken, sur, points, summary)
}

object KhajRules {
    const val TARGET = 62
    const val LAST_PLAY_MILLIS = 2300
    const val SCORE_MILLIS = 20_000
    const val DEAL_MILLIS = 1500
    const val FINAL_DEAL_MILLIS = 3400
    fun dealMillis(stock: Int) = if (stock == 0) FINAL_DEAL_MILLIS else DEAL_MILLIS

    private fun deal(deck: List<Card>, players: Int) = List(players) { deck.subList(4*it,4*it+4) }

    fun start(random: Random = Random.Default, players: Int = 2): KhajState {
        require(players == 2 || players == 4)
        val deck = Deck.shuffled(random)
        val remaining = deck.drop(4*players)
        val table = remaining.filterNot { it.rank == Rank.JACK }.take(4)
        return KhajState(deal(deck,players),table,(remaining - table.toSet()).shuffled(random),0)
    }

    private val Card.number get() = if (rank == Rank.ACE) 1 else rank.order

    /** Different suits of the same rank remain separate choices. An empty capture is legal only on a miss. */
    fun choices(card: Card, table: List<Card>): List<List<Card>> {
        val groups = mutableListOf<List<Card>>()
        when (card.rank) {
            Rank.KING, Rank.QUEEN -> table.filter { it.rank == card.rank }.forEach { groups.add(listOf(it)) }
            Rank.JACK -> groups.add(table.filter { it.number <= 11 })
            else -> {
                val path = mutableListOf<Card>()
                fun find(start: Int, remaining: Int) {
                    if (remaining == 0) {
                        groups.add(path.toList())
                        return
                    }
                    for (i in start until table.size) {
                        val candidate = table[i]
                        if (candidate.number > remaining) continue
                        path.add(candidate)
                        find(i + 1, remaining - candidate.number)
                        path.removeAt(path.lastIndex)
                    }
                }
                find(0, 11 - card.number)
            }
        }
        return groups.ifEmpty { listOf(emptyList()) }
    }

    private fun value(card: Card) = when {
        card.rank == Rank.JACK || card.rank == Rank.ACE -> 1
        card.suit == Suit.CLUBS && card.rank == Rank.TWO -> 2
        card.suit == Suit.DIAMONDS && card.rank == Rank.TEN -> 3
        else -> 0
    }

    private fun tally(cards: List<Card>, surs: Int) = KhajTally(cards.sumOf(::value),
        if (cards.count { it.suit == Suit.CLUBS } >= 7) 7 else 0, 5 * surs)

    fun score(cards: List<Card>, surs: Int) = tally(cards, surs).total

    fun play(state: KhajState, card: Card, take: List<Card>, random: Random = Random.Default): KhajState {
        val me = state.turn
        require(state.winner == null && card in state.hands[me])
        val picked = take.toSet()
        require(picked.size == take.size && choices(card, state.table).any { it.size == take.size && picked.containsAll(it) })
        val hands = state.hands.toMutableList()
        hands[me] = hands[me] - card
        val table = if (take.isEmpty()) state.table + card else state.table - picked
        val piles = state.piles.toMutableList()
        val surs = state.surs.toMutableList()
        val sur = table.isEmpty() && card.rank != Rank.JACK && state.stock.isNotEmpty()
        val side = me % 2 // Opposite seats share one pile, including the seven-club threshold.
        val players = hands.size
        if (sur) surs[side]++
        var captures = if (state.points.isEmpty()) state.captures else emptyList()
        if (take.isNotEmpty()) {
            piles[side] = piles[side] + take + card
            captures = captures + KhajCapture(me,take + card)
        }
        val next = state.copy(hands = hands, table = table, turn = (me+1)%players, piles = piles, surs = surs,
            captures = captures, lastPlay = null,
            lastTaker = if (take.isEmpty()) state.lastTaker else me, last = card, taken = take, sur = sur,
            points = emptyList(), summary = emptyList())
        if (hands.any { it.isNotEmpty() }) return next
        if (state.stock.isNotEmpty()) {
            return next.copy(hands = deal(state.stock,players), stock = state.stock.drop(players*4))
        }
        val collector = checkNotNull(next.lastTaker)
        if (table.isNotEmpty()) captures = captures + KhajCapture(collector,table)
        val lastPlay = next.view()
        piles[collector%2] = piles[collector%2] + table
        val summary = List(2) { tally(piles[it], surs[it]) }
        val points = summary.map { it.total }
        val totals = List(2) { state.scores[it] + points[it] }
        if (totals.max() >= TARGET && totals[0] != totals[1]) {
            return next.copy(table = emptyList(), captures = captures, lastPlay = lastPlay, points = points, summary = summary, scores = totals, winner = totals.indexOf(totals.max()))
        }
        return start(random,players).copy(scores = totals, round = state.round+1, turn = state.round % players,
            points = points, summary = summary, captures = captures, lastPlay = lastPlay)
    }

    /** Uses only the bot's own cards and the face-up table. */
    fun bot(state: KhajState): Pair<Card,List<Card>> =
        state.hands[state.turn].flatMap { card -> choices(card,state.table).map { card to it } }
            .maxBy { (card, take) ->
                fun weight(c: Card) = 1 + value(c)*4 + if (c.suit == Suit.CLUBS) 3 else 0
                val sur = take.size == state.table.size && card.rank != Rank.JACK && state.stock.isNotEmpty()
                if (take.isEmpty()) -weight(card)
                else weight(card) + take.sumOf(::weight) + if (sur) 20 else 0
            }
}
