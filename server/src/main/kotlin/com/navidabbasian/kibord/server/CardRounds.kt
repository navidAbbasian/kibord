package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.core.cards.Card
import com.navidabbasian.kibord.core.cards.Suit
import com.navidabbasian.kibord.games.hokm.engine.*
import com.navidabbasian.kibord.games.shelem.engine.*
import com.navidabbasian.kibord.games.uno.engine.*
import com.navidabbasian.kibord.protocol.Choice
import com.navidabbasian.kibord.protocol.Scene

private fun Card.label() = "${suit.symbol} ${rank.label}"
private fun Card.choice() = Choice(id, label())
private fun trumps() = Suit.entries.map { Choice(it.name, "${it.symbol} ${it.persian}") }
private fun team(n: Int) = listOf(n, n + 2)
private fun scores(seat: Int, values: List<Int>) =
    "تیم تو ${seat % 2 + 1}  ·  امتیاز تیم‌ها ${values.joinToString(" و ")}"

internal class HokmRound : Round() {
    private var game = HokmRules.startHand(
        HokmRules.newMatch(HokmVariant.FOUR, 3, HokmRules.firstHakemDeal(HokmVariant.FOUR, shuffle).hakem), shuffle
    )
    override val turn get() = if (game.phase == HokmPhase.CHOOSE_TRUMP) game.hakem else game.turn
    override val winners get() = game.matchWinnerTeam?.let(::team)
    private var last = emptyList<String>()
    override fun view(seat: Int): Scene {
        val title = if (game.phase == HokmPhase.CHOOSE_TRUMP) "انتخاب حکم" else "حکم ${game.trump?.persian.orEmpty()}"
        return Scene(scores(seat, game.scores) + "\n$title  ·  دست‌ها ${game.teamTricksAll.joinToString(" و ")}",
            options(seat) {
                if (game.phase == HokmPhase.CHOOSE_TRUMP) trumps()
                else HokmRules.legalMoves(game, seat).map(Card::choice)
            }, game.hands[seat].map(Card::label),
            game.trick.map { "${it.seat + 1} · ${it.card.label()}" }.ifEmpty { last },
            cards = game.hands[seat], played = game.trick.map { it.card })
    }

    override fun apply(key: String, input: String) {
        game = if (game.phase == HokmPhase.CHOOSE_TRUMP) HokmRules.chooseTrump(game, Suit.valueOf(key))
        else HokmRules.play(game, turn, requireNotNull(Card.parse(key)))
        if (game.trickComplete) {
            last = listOf("دست قبل") + game.trick.map { "${it.seat + 1} · ${it.card.label()}" }
            game = HokmRules.collectTrick(game)
            if (game.phase == HokmPhase.HAND_OVER) game = HokmRules.startHand(game, shuffle)
        }
    }

    override fun bot() = (if (game.phase == HokmPhase.CHOOSE_TRUMP) HokmBot.chooseTrump(game.hands[turn]).name
        else HokmBot.choosePlay(game, turn).id) to ""
}

internal class ShelemRound : Round() {
    private var game = ShelemEngine.newMatch(ShelemSettings(targetScore = 500), shuffle)
    private val discards = mutableListOf<Card>()
    private var last = emptyList<String>()
    override val turn get() = if (game.phase == ShelemPhase.BIDDING) game.bidTurn else game.turn
    override val winners get() = game.matchWinner?.let(::team)

    override fun view(seat: Int): Scene {
        val stage = when (game.phase) {
            ShelemPhase.BIDDING -> "خواندن  ·  بیشترین پیشنهاد ${game.highBid ?: 0}"
            ShelemPhase.DISCARDING -> "خواباندن ۴ برگ" + if (turn == seat) " · ${discards.size} انتخاب شده" else ""
            ShelemPhase.TRUMP -> "انتخاب حکم"
            else -> "تعهد ${game.contract}  ·  حکم ${game.trump?.persian.orEmpty()}  ·  دست ${game.tricksPlayed}"
        }
        val table = if (game.phase == ShelemPhase.BIDDING) game.bids.mapIndexed { i,b ->
            "${i + 1} · " + if (i in game.passed) "پاس" else b?.toString().orEmpty()
        } else game.trick.mapIndexed { i,c -> "${game.trickPlayer(i) + 1} · ${c.label()}" }.ifEmpty { last }
        return Scene(scores(seat, game.scores) + "\n$stage", options(seat) {
            when (game.phase) {
                ShelemPhase.BIDDING -> buildList {
                    if (ShelemEngine.canPass(game, turn)) add(Choice("pass","پاس"))
                    ShelemEngine.availableBids(game, turn).forEach { add(Choice(it.toString(), it.toString())) }
                }
                ShelemPhase.DISCARDING -> (game.hands[seat] - discards.toSet()).map(Card::choice) +
                    if (discards.isEmpty()) emptyList() else listOf(Choice("undo", "برگشت"))
                ShelemPhase.TRUMP -> trumps()
                else -> ShelemEngine.legalPlaysFor(game, seat).map(Card::choice)
            }
        }, (game.hands[seat] - discards.toSet()).map(Card::label), table,
            cards = game.hands[seat] - discards.toSet(), played = game.trick)
    }

    override fun apply(key: String, input: String) {
        when (game.phase) {
            ShelemPhase.BIDDING -> game = if (key == "pass") ShelemEngine.pass(game, turn) else ShelemEngine.bid(game, turn, key.toInt())
            ShelemPhase.DISCARDING -> {
                if (key == "undo") discards.removeAt(discards.lastIndex) else discards += requireNotNull(Card.parse(key))
                if (discards.size == 4) {
                    game = ShelemEngine.discard(game, discards.toList())
                    discards.clear()
                }
            }
            ShelemPhase.TRUMP -> game = ShelemEngine.chooseTrump(game, Suit.valueOf(key))
            ShelemPhase.PLAYING -> {
                game = ShelemEngine.play(game, turn, requireNotNull(Card.parse(key)))
                if (game.trickWinner != null) {
                    last = listOf("دست قبل") + game.trick.mapIndexed { i,c -> "${game.trickPlayer(i)+1} · ${c.label()}" }
                    game = ShelemEngine.collectTrick(game)
                    if (game.phase == ShelemPhase.HAND_OVER) game = ShelemEngine.nextHand(game, shuffle)
                }
            }
            else -> error("round ended")
        }
    }

    override fun bot(): Pair<String, String> {
        val hand = game.hands[turn]
        val key = when (game.phase) {
            ShelemPhase.BIDDING -> ShelemBot.decideBid(game, turn, shuffle)?.toString() ?: "pass"
            ShelemPhase.DISCARDING -> ShelemBot.chooseDiscards(hand, ShelemBot.chooseTrump(hand))
                .first { it !in discards }.id
            ShelemPhase.TRUMP -> ShelemBot.chooseTrump(hand).name
            else -> ShelemBot.choosePlay(game, turn, shuffle).id
        }
        return key to ""
    }
}

private val UnoColor.fa get() = listOf("قرمز", "زرد", "سبز", "آبی")[ordinal]
private fun UnoCard.label() = (color?.fa?.plus(" ") ?: "") + when (kind) {
    UnoKind.NUMBER -> number.toString()
    UnoKind.REVERSE -> "برعکس"
    UnoKind.SKIP -> "رد نوبت"
    UnoKind.DRAW_TWO -> "+۲"
    UnoKind.WILD -> "رنگ"
    UnoKind.WILD_DRAW_FOUR -> "+۴"
}

internal class ColorRound(private val count: Int) : Round() {
    private var game = UnoEngine.newMatch(UnoSettings(players = count, target = 0), shuffle)
    override val turn get() = game.unoPending ?: game.turn
    override val turnSeconds get() = if (game.unoPending!=null) 6 else 30
    override val winners get() = game.matchWinner?.let(::listOf)

    private fun choices(): List<Choice> = when {
        game.unoPending != null -> listOf(Choice("call", "اونو!"), Choice("penalty", "جریمهٔ دو برگ"))
        game.phase == UnoPhase.CHOOSE_COLOR -> UnoColor.entries.map { Choice(it.name, it.fa) }
        game.pendingDraw > 0 -> listOf(Choice("penaltyDraw", "کشیدن جریمه"))
        else -> buildList {
            UnoEngine.legalPlays(game, turn).forEach { card ->
                if (card.isWild) UnoColor.entries.forEach { color ->
                    add(Choice("${card.id}:${color.name}", "${card.label()} · ${color.fa}"))
                } else add(Choice(card.id.toString(), card.label()))
            }
            if (game.drawnCard == null) add(Choice("draw", "یک برگ بکش")) else add(Choice("keep", "نگه دار"))
        }
    }

    override fun view(seat: Int) = Scene(
        "روی زمین  ${game.topCard.label()}  ·  رنگ ${game.currentColor?.fa ?: "؟"}  " +
            if (game.direction == 1) "↻" else "↺",
        options(seat, ::choices), game.hands[seat].map { it.label() },
        game.hands.mapIndexed { i, hand -> "${i+1} · ${hand.size} برگ" },
        colors = game.hands[seat], top = game.topCard,
    )

    override fun apply(key: String, input: String) {
        game = when {
            key == "call" -> UnoEngine.callUno(game, turn)
            key == "penalty" -> UnoEngine.penalizeUno(game)
            key == "draw" -> UnoEngine.drawCard(game, turn)
            key == "keep" -> UnoEngine.keepDrawn(game)
            key == "penaltyDraw" -> UnoEngine.resolvePendingDraw(game)
            game.phase == UnoPhase.CHOOSE_COLOR -> UnoEngine.chooseStartColor(game, UnoColor.valueOf(key))
            else -> {
                val card = game.hands[turn].first { it.id.toString() == key.substringBefore(':') }
                val color = if (card.isWild) UnoColor.valueOf(key.substringAfter(':')) else null
                if (game.drawnCard != null) UnoEngine.playDrawn(game, color)
                else UnoEngine.playCard(game, turn, card, color)
            }
        }
    }
    override fun bot(): Pair<String, String> {
        if (game.unoPending != null || game.phase != UnoPhase.PLAYING) return super.bot()
        val card = UnoBot.choosePlay(game, turn, shuffle) ?: return super.bot()
        val key = if (card.isWild) "${card.id}:${UnoBot.pickColor(game.hands[turn],shuffle).name}" else card.id.toString()
        return key to ""
    }
}
