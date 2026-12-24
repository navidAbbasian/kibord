package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.core.cards.Card
import com.navidabbasian.kibord.core.cards.Suit
import com.navidabbasian.kibord.games.hokm.engine.*
import com.navidabbasian.kibord.games.shelem.engine.*
import com.navidabbasian.kibord.games.uno.engine.*
import com.navidabbasian.kibord.games.khaj.KhajRules
import com.navidabbasian.kibord.protocol.HokmView
import com.navidabbasian.kibord.protocol.Choice
import com.navidabbasian.kibord.protocol.Scene
import com.navidabbasian.kibord.protocol.GameVariant

private fun Card.label() = "${suit.symbol} ${rank.label}"
private fun Card.choice() = Choice(id, label())
private fun trumps() = Suit.entries.map { Choice(it.name, "${it.symbol} ${it.persian}") }
private fun team(n: Int) = listOf(n, n + 2)
private fun scores(seat: Int, values: List<Int>) =
    "تیم تو ${seat % 2 + 1}  ·  امتیاز تیم‌ها ${values.joinToString(" و ")}"

internal class HokmRound(private val count: Int, goal: Int) : Round() {
    private var seats = (0 until count).toList()
    private val variant = HokmVariant.entries.single { it.playerCount == count }
    private var game = HokmRules.startHand(
        if (count == 3) MordabadiRules.newMatch(goal, shuffle)
        else HokmRules.newMatch(variant, goal, HokmRules.firstHakemDeal(variant, shuffle).hakem), shuffle
    )
    private var pending: BotCollect? = null
    private var previous = emptyList<TrickCard>()
    private val actor get() = pending?.debtor ?: MordabadiRules.collector(game)
        ?: if (game.phase == HokmPhase.CHOOSE_TRUMP) game.hakem else game.turn
    override val turn get() = seats[actor]
    override fun competing(seat: Int) = seat in seats
    override val winners get() = game.matchWinnerTeam?.let { if (count == 4) team(it) else listOf(seats[it]) }

    private fun demandKey(debtor: Int, suit: Suit) = "take/$debtor/${suit.name}"
    private fun demands() = buildList {
        for (debtor in MordabadiRules.debtors(game)) {
            val suits = MordabadiRules.availableSuits(game, actor).toMutableList()
            if (MordabadiRules.canDemandTrump(game, actor, debtor)) suits.add(checkNotNull(game.trump))
            suits.forEach { suit -> add(Choice(demandKey(debtor,suit), "${suit.symbol} ${suit.persian}", from = debtor)) }
        }
    }

    override fun view(seat: Int): Scene {
        val hand = game.hands.getOrNull(seats.indexOf(seat)).orEmpty()
        val title = if (game.phase == HokmPhase.CHOOSE_TRUMP) "انتخاب حکم" else "حکم ${game.trump?.persian.orEmpty()}"
        val standing = when {
            count == 4 -> scores(seat, game.scores)
            game.isMordabadi -> "مردابادی · بدهی " + game.totalDebts.joinToString(" و ")
            else -> "امتیاز " + game.scores.joinToString(" و ")
        }
        fun labels(cards: List<TrickCard>) = cards.map { "${seats[it.seat]+1} · ${it.card.label()}" }
        val moves = options(seat) {
            when (game.phase) {
                HokmPhase.CHOOSE_TRUMP -> trumps()
                HokmPhase.COLLECTION -> if (pending == null) demands() else hand.map(Card::choice)
                else -> HokmRules.legalMoves(game, actor).map(Card::choice)
            }
        }
        return Scene(standing + "\n$title  ·  دست‌ها ${game.teamTricksAll.joinToString(" و ")}",
            moves, hand.map(Card::label), labels(game.trick).ifEmpty {
                if (previous.isEmpty()) emptyList() else listOf("دست قبل") + labels(previous)
            }, cards = hand, played = game.trick.map { it.card },
            hokm = HokmView(seats, game.hands.map { it.size }, game.phase, game.hakem, game.trump,
                game.teamTricksAll, game.scores, game.quotas, game.totalDebts, game.balances,
                game.trick, previous, pending != null))
    }

    override fun apply(key: String, input: String) {
        when (game.phase) {
            HokmPhase.CHOOSE_TRUMP -> game = HokmRules.chooseTrump(game, Suit.valueOf(key))
            HokmPhase.COLLECTION -> {
                val request = pending
                if (request != null) {
                    game = MordabadiRules.exchange(game, request.debtor, request.suit, requireNotNull(Card.parse(key))).state
                    pending = null
                } else {
                    val (_, id, name) = key.split('/')
                    val debtor = id.toInt()
                    val suit = Suit.valueOf(name)
                    if (MordabadiRules.debtorVoidIn(game, debtor, suit)) pending = BotCollect(debtor, suit)
                    else game = MordabadiRules.exchange(game, debtor, suit).state
                }
            }
            else -> game = HokmRules.play(game, actor, requireNotNull(Card.parse(key)))
        }
        if (!game.trickComplete) return
        previous = game.trick
        game = HokmRules.collectTrick(game)
        if (game.phase == HokmPhase.HAND_OVER) {
            previous = emptyList()
            if (game.lastResult?.eliminatedSeat != null) {
                val duel = MordabadiRules.startDuel(game, shuffle)
                seats = duel.seats
                game = duel.state
            } else game = HokmRules.startHand(game, shuffle)
        }
    }

    override fun bot(): Pair<String, String> {
        val key = when (game.phase) {
            HokmPhase.CHOOSE_TRUMP -> HokmBot.chooseTrump(game.hands[actor]).name
            HokmPhase.COLLECTION -> if (pending != null) MordabadiRules.botWorstCard(game, actor).id
                else MordabadiRules.botCollect(game)?.let { demandKey(it.debtor,it.suit) } ?: demands().first().key
            else -> HokmBot.choosePlay(game, actor).id
        }
        return key to ""
    }
}

internal class KhajRound : Round() {
    private var game = KhajRules.start(shuffle)
    override val breakMillis get() = when {
        game.winner != null -> 0
        game.points.isNotEmpty() -> KhajRules.SCORE_MILLIS
        game.last != null && game.hands.all { it.size == 4 } -> KhajRules.DEAL_MILLIS
        else -> 0
    }
    override val turn get() = game.turn
    override val winners get() = game.winner?.let { listOf(it) }
    override fun view(seat: Int): Scene {
        val hand = game.hands[seat]
        return Scene("۷ خاج · " + game.scores.joinToString(" و "), options(seat) { hand.map(Card::choice) },
            hand.map(Card::label), cards = hand, khaj = game.view())
    }
    override fun apply(key: String, input: String) {
        val selected = if (input.isEmpty()) emptyList() else input.split(',').map { requireNotNull(Card.parse(it)) }
        game = KhajRules.play(game, requireNotNull(Card.parse(key)), selected, shuffle)
    }
    override fun bot() = KhajRules.bot(game).let { (card,take) -> card.id to take.joinToString(",") { it.id } }
}

internal class ShelemRound(goal: Int, bonus: Boolean) : Round() {
    private var game = ShelemEngine.newMatch(ShelemSettings(targetScore = goal, shelemBonus = bonus), shuffle)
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

internal class ColorRound(private val count: Int, variant: GameVariant, goal: Int) : Round() {
    private val mode = when (variant) {
        GameVariant.SEVEN_ZERO -> UnoMode.SEVEN_ZERO
        GameVariant.MERCILESS -> UnoMode.MERCILESS
        else -> UnoMode.CLASSIC
    }
    private var game = UnoEngine.newMatch(UnoSettings(mode, players = count, target = goal), shuffle)
    override var breakMillis = 0
        private set
    override val turn get() = game.unoPending ?: game.turn
    override val turnSeconds get() = if (game.unoPending!=null) 6 else 30
    override val winners get() = game.matchWinner?.let(::listOf)

    private fun choices(): List<Choice> = when {
        game.unoPending != null -> listOf(Choice("call", "اونو!"), Choice("penalty", "جریمهٔ دو برگ"))
        game.phase == UnoPhase.CHOOSE_COLOR -> UnoColor.entries.map { Choice(it.name, it.fa) }
        game.phase == UnoPhase.CHOOSE_SWAP -> (0 until count).filter { it != turn }
            .map { Choice("swap/$it", "تعویض با نفر ${it+1}", to = it) }
        else -> buildList {
            UnoEngine.legalPlays(game, turn).forEach { card ->
                if (card.isWild) UnoColor.entries.forEach { color ->
                    add(Choice("${card.id}:${color.name}", "${card.label()} · ${color.fa}"))
                } else add(Choice(card.id.toString(), card.label()))
            }
            if (game.pendingDraw > 0) add(Choice("penaltyDraw", "کشیدن ${game.pendingDraw} کارت جریمه"))
            else if (game.drawnCard == null) add(Choice("draw", "یک برگ بکش")) else add(Choice("keep", "نگه دار"))
        }
    }

    override fun view(seat: Int) = Scene(
        "روی زمین  ${game.topCard.label()}  ·  رنگ ${game.currentColor?.fa ?: "؟"}  " +
            if (game.direction == 1) "↻" else "↺",
        options(seat, ::choices), game.hands[seat].map { it.label() },
        game.hands.mapIndexed { i, hand -> "${i+1} · ${hand.size} برگ" },
        colors = game.hands[seat], top = game.topCard, pendingDraw = game.pendingDraw,
        unoScores = game.totals, unoRound = game.roundNumber,
    )

    override fun apply(key: String, input: String) {
        game = when {
            key.startsWith("swap/") -> UnoEngine.chooseSwap(game, key.substringAfter("/").toInt())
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
        breakMillis = if (game.phase==UnoPhase.ROUND_OVER) {
            game = UnoEngine.newRound(game,shuffle)
            4000
        } else 0
    }
    override fun bot(): Pair<String, String> {
        if (game.unoPending != null) return super.bot()
        if (game.phase == UnoPhase.CHOOSE_SWAP) return "swap/${UnoBot.chooseSwapTarget(game,turn)}" to ""
        if (game.phase != UnoPhase.PLAYING) return super.bot()
        val card = (if (game.pendingDraw > 0) UnoBot.chooseStack(game,turn,shuffle)
            else UnoBot.choosePlay(game, turn, shuffle)) ?: return super.bot()
        val key = if (card.isWild) "${card.id}:${UnoBot.pickColor(game.hands[turn],shuffle).name}" else card.id.toString()
        return key to ""
    }
}
