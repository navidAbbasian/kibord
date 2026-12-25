package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.core.cards.Card
import com.navidabbasian.kibord.core.cards.Suit
import com.navidabbasian.kibord.games.hokm.engine.*
import com.navidabbasian.kibord.games.shelem.engine.*
import com.navidabbasian.kibord.games.uno.engine.*
import com.navidabbasian.kibord.games.khaj.KhajRules
import com.navidabbasian.kibord.protocol.HokmView
import com.navidabbasian.kibord.protocol.ShelemView
import com.navidabbasian.kibord.protocol.Choice
import com.navidabbasian.kibord.protocol.Scene
import com.navidabbasian.kibord.protocol.DraftView
import com.navidabbasian.kibord.protocol.SwapView
import com.navidabbasian.kibord.protocol.HokmReport
import com.navidabbasian.kibord.protocol.GameVariant

private fun Card.label() = "${suit.symbol} ${rank.label}"
private fun Card.choice() = Choice(id, label())
private fun trumps() = Suit.entries.map { Choice(it.name, "${it.symbol} ${it.persian}") }
private fun team(n: Int) = listOf(n, n + 2)
private fun scores(seat: Int, values: List<Int>) =
    "تیم تو ${seat % 2 + 1}  ·  امتیاز تیم‌ها ${values.joinToString(" و ")}"

/** Freeze the public table and each player's own hand before dealing the next one. */
internal abstract class TrickRound(private val size: Int) : Round() {
    protected var reports = emptyList<Scene>()
    override fun pausedScene(seat: Int, remaining: Int) =
        if (remaining <= REPORT_MS && reports.isNotEmpty()) reports[seat] else breakView(seat)
    protected companion object { const val REPORT_MS = 14000 }
    private var frames = emptyList<Scene>()
    final override var breakMillis = 0
        private set
    protected fun clearPause() {
        reports = emptyList()
        frames = emptyList()
        breakMillis = 0
    }
    protected fun hold(ms: Int, caption: String, frame: (Int) -> Scene = ::view) {
        frames = List(size) { frame(it).copy(moves = emptyList(), transition = caption) }
        breakMillis = ms
    }
    override fun breakView(seat: Int) = frames.getOrNull(seat) ?: view(seat)
}

internal class HokmRound(private val count: Int, goal: Int) : TrickRound(count) {
    override fun continuesTurn(key: String) = key == "peek"
    private var seats = (0 until count).toList()
    private val variant = HokmVariant.entries.single { it.playerCount == count }
    private var game = HokmRules.startHand(
        if (count == 3) MordabadiRules.newMatch(goal, shuffle)
        else HokmRules.newMatch(variant, goal, HokmRules.firstHakemDeal(variant, shuffle).hakem), shuffle
    )
    private var pending: BotCollect? = null
    private val actor get() = pending?.debtor ?: MordabadiRules.collector(game)
        ?: if (game.phase == HokmPhase.CHOOSE_TRUMP) game.hakem else game.turn
    override val turn get() = seats[actor]
    override fun competing(seat: Int) = seat in seats
    override val winners get() = game.matchWinnerTeam?.let { if (count == 4) team(it) else listOf(seats[it]) }

    private fun demandKey(debtor: Int, suit: Suit) = "take/$debtor/${suit.name}"
    private fun demands() = buildList {
        for (debtor in MordabadiRules.debtors(game)) {
            val suits = MordabadiRules.availableSuits(game, actor).toMutableList()
            if (MordabadiRules.canDemandTrump(game, actor, debtor)) suits.add(0,checkNotNull(game.trump))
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
                HokmPhase.DRAFT -> listOf(
                    if (game.peeked) Choice("keep","برداشتن اولی") else Choice("peek","دیدن اولی"),
                    Choice("skip","رد اولی و برداشتن دومی"))
                HokmPhase.CHOOSE_TRUMP -> trumps()
                HokmPhase.COLLECTION -> if (pending == null) demands() else hand.map(Card::choice)
                else -> HokmRules.legalMoves(game, actor).map(Card::choice)
            }
        }
        return Scene(standing + "\n$title  ·  دست‌ها ${game.teamTricksAll.joinToString(" و ")}",
            moves, hand.map(Card::label), labels(game.trick), cards = hand, played = game.trick.map { it.card },
            hokm = HokmView(seats, game.hands.map { it.size }, game.phase, game.hakem, game.trump,
                game.teamTricksAll, game.scores, game.quotas, game.totalDebts, game.balances,
                game.trick, emptyList(), pending != null,
                draft = if (game.phase != HokmPhase.DRAFT) null else DraftView(game.stock.size,
                    game.stock.first().takeIf { game.peeked && seat == turn })),
            hokmReport = game.lastResult?.takeIf { game.phase == HokmPhase.MATCH_OVER }?.let {
                HokmReport(game.handNumber,it,seats,game.scores)
            })
    }

    private fun swap(out: ExchangeOutcome) {
        game = out.state
        pending = null
        hold(3250, "وصول طلب · " + out.suit.persian) { seat ->
            val private = seat == seats[out.collector] || seat == seats[out.debtor]
            val scene = view(seat)
            scene.copy(hokm = scene.hokm!!.copy(exchange = SwapView(out.collector, out.debtor,
                out.gaveCard.takeIf { private }, out.tookCard.takeIf { private })))
        }
    }

    override fun apply(key: String, input: String) {
        clearPause()
        when (game.phase) {
            HokmPhase.DRAFT -> {
                val picker = actor
                val received = game.stock[if (key == "keep") 0 else 1]
                game = HokmRules.draft(game,key)
                if (key != "peek") hold(950, if (key == "keep") "برداشتن کارت اول" else "برداشتن کارت دوم") { seat ->
                    val scene = view(seat)
                    scene.copy(hokm = scene.hokm!!.copy(draft = DraftView(game.stock.size,
                        picked = picker, second = key == "skip", received = received.takeIf { seats[picker] == seat })))
                }
            }
            HokmPhase.CHOOSE_TRUMP -> game = HokmRules.chooseTrump(game, Suit.valueOf(key))
            HokmPhase.COLLECTION -> {
                val request = pending
                if (request != null) {
                    swap(MordabadiRules.exchange(game, request.debtor, request.suit, requireNotNull(Card.parse(key))))
                } else {
                    val (_, id, name) = key.split('/')
                    val debtor = id.toInt()
                    val suit = Suit.valueOf(name)
                    if (MordabadiRules.debtorVoidIn(game, debtor, suit)) pending = BotCollect(debtor, suit)
                    else swap(MordabadiRules.exchange(game, debtor, suit))
                }
            }
            else -> game = HokmRules.play(game, actor, requireNotNull(Card.parse(key)))
        }
        if (!game.trickComplete) return
        val won = seats[requireNotNull(game.trickLeader)]
        val next = HokmRules.collectTrick(game)
        val over = next.phase != HokmPhase.PLAYING
        val frames = List(count,::view)
        game = next
        val label = when {
            next.lastResult?.eliminatedSeat != null -> "پایان دور · شروع دوئل"
            over -> "پایان دور"
            else -> "جمع کردن دست"
        }
        hold(2300 + if (over) REPORT_MS else 0, label) { i ->
            val scene = frames[i]
            scene.copy(trickWinner = won, hokm = scene.hokm!!.copy(tricks = next.teamTricksAll, debts = next.totalDebts, scores = next.scores))
        }
        if (over) {
            val report = HokmReport(game.handNumber,requireNotNull(game.lastResult),seats,
                if (game.isMordabadi) game.totalDebts else game.scores)
            reports = List(count) { Scene(label, hokmReport = report, transition = label) }
        }
        if (game.phase == HokmPhase.HAND_OVER) {
            if (game.lastResult?.eliminatedSeat != null) {
                val duel = MordabadiRules.startDuel(game, shuffle)
                seats = duel.seats
                game = duel.state
            } else game = HokmRules.startHand(game, shuffle)
        }
    }

    override fun bot(): Pair<String, String> {
        val key = when (game.phase) {
            HokmPhase.DRAFT -> HokmRules.draftBot(game)
            HokmPhase.CHOOSE_TRUMP -> HokmBot.chooseTrump(game.hands[actor]).name
            HokmPhase.COLLECTION -> if (pending != null) MordabadiRules.botWorstCard(game, actor).id
                else MordabadiRules.botCollect(game)?.let { demandKey(it.debtor,it.suit) } ?: demands().first().key
            else -> HokmBot.choosePlay(game, actor).id
        }
        return key to ""
    }
}

internal class KhajRound(private val count: Int = 2) : Round() {
    private var game = KhajRules.start(shuffle,count)
    override val breakMillis get() = when {
        game.winner != null -> KhajRules.LAST_PLAY_MILLIS
        game.points.isNotEmpty() -> KhajRules.LAST_PLAY_MILLIS + KhajRules.SCORE_MILLIS
        game.last != null && game.hands.all { it.size == 4 } -> KhajRules.dealMillis(game.stock.size)
        else -> 0
    }
    override val turn get() = game.turn
    override val winners get() = game.winner?.let { if (count == 4) team(it) else listOf(it) }
    override fun view(seat: Int): Scene {
        val hand = game.hands[seat]
        val result = game.winner != null
        val visible = if (result || game.points.isEmpty()) game.view()
            else game.copy(points=emptyList(),summary=emptyList()).view()
        return Scene("۷ خاج (۴ برگ) · " + game.scores.joinToString(" و "), options(seat) { hand.map(Card::choice) },
            hand.map(Card::label), cards = hand, khaj = visible)
    }
    override fun apply(key: String, input: String) {
        val selected = if (input.isEmpty()) emptyList() else input.split(',').map { requireNotNull(Card.parse(it)) }
        game = KhajRules.play(game, requireNotNull(Card.parse(key)), selected, shuffle)
    }
    override fun pausedScene(seat: Int, remaining: Int): Scene {
        val last = game.lastPlay
        if (last == null) return view(seat)
        if (game.winner != null || remaining > KhajRules.SCORE_MILLIS)
            return Scene("۷ خاج (۴ برگ)",khaj=last,transition="آخرین برگ")
        return Scene("امتیازهای دست",khaj=game.view())
    }
    override fun bot() = KhajRules.bot(game).let { (card,take) -> card.id to take.joinToString(",") { it.id } }
}

internal class ShelemRound(goal: Int, bonus: Boolean) : TrickRound(4) {
    override fun continuesTurn(key: String) = game.phase == ShelemPhase.DISCARDING && discards.isNotEmpty()
    private var game = ShelemEngine.newMatch(ShelemSettings(targetScore = goal, shelemBonus = bonus), shuffle)
    private val discards = mutableListOf<Card>()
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
        } else game.trick.mapIndexed { i,c -> "${game.trickPlayer(i) + 1} · ${c.label()}" }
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
            cards = game.hands[seat] - discards.toSet(), played = game.trick,
            shelem = projection(seat,game), trickWinner = game.trickWinner)
    }

    private fun projection(seat: Int, state: ShelemState): ShelemView {
        val done = state.phase == ShelemPhase.HAND_OVER || state.phase == ShelemPhase.MATCH_OVER
        return ShelemView(state.declarer,state.contract,
            List(2) { state.livePoints(it,done || seat == state.declarer) },state.tricksTaken,
            if (done) state.history else emptyList())
    }

    override fun apply(key: String, input: String) {
        clearPause()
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
                    val next = ShelemEngine.collectTrick(game)
                    val over = next.phase != ShelemPhase.PLAYING
                    hold(2300 + if (over) REPORT_MS else 0, "جمع کردن دست") { seat ->
                        view(seat).copy(shelem = projection(seat,next).copy(history = emptyList()))
                    }
                    game = next
                    if (over) reports = List(4) { Scene("جدول امتیازات", shelem = projection(it,next), transition = "پایان دست") }
                    if (game.phase == ShelemPhase.HAND_OVER) {
                        game = ShelemEngine.nextHand(game, shuffle)
                    }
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
    UnoKind.SHIFT -> "◐"
    UnoKind.BATTERY -> "ϟ"
    UnoKind.ASSIST -> "⇉"
    UnoKind.NUMBER -> number.toString()
    UnoKind.REVERSE -> "برعکس"
    UnoKind.SKIP -> "رد نوبت"
    UnoKind.DRAW_TWO -> "+۲"
    UnoKind.WILD -> "رنگ"
    UnoKind.WILD_DRAW_FOUR -> "+۴"
}

internal class ColorRound(private val count: Int, variant: GameVariant, goal: Int) : Round() {
    private val mode = when (variant) {
        GameVariant.ECLIPSE -> UnoMode.ECLIPSE
        GameVariant.SPARK -> UnoMode.SPARK
        GameVariant.RELAY -> UnoMode.RELAY
        GameVariant.SEVEN_ZERO -> UnoMode.SEVEN_ZERO
        GameVariant.MERCILESS -> UnoMode.MERCILESS
        GameVariant.DRAW_UNTIL -> UnoMode.DRAW_UNTIL
        GameVariant.FORCED_PLAY -> UnoMode.FORCED_PLAY
        GameVariant.MIXED_STACK -> UnoMode.MIXED_STACK
        else -> UnoMode.CLASSIC
    }
    private var game = UnoEngine.newMatch(UnoSettings(mode, players = count, target = goal), shuffle)
    private val openingMillis get() = game.penalty?.takeIf { it.opening }?.pauseMillis ?: 0
    override var breakMillis = openingMillis
        private set
    override val turn get() = game.turn
    override fun continuesTurn(key: String) = game.drawnCard != null ||
        game.phase == UnoPhase.CHOOSE_SWAP
    override val winners get() = game.matchWinner?.let { if(game.paired) team(it%2) else listOf(it) }

    private var lastPlays = emptyList<Scene>()
    override fun pausedScene(seat: Int, remaining: Int): Scene = when {
        lastPlays.isEmpty() -> breakView(seat)
        remaining > 4000 + openingMillis -> lastPlays[seat]
        remaining > openingMillis -> view(seat).copy(moves = emptyList(),unoGain = lastPlays[seat].unoGain)
        else -> breakView(seat)
    }

    private fun choices(): List<Choice> = when {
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
            else if (UnoEngine.canDraw(game,turn)) add(Choice("draw", if (mode == UnoMode.DRAW_UNTIL) "تا جور بشه" else "یک برگ بکش"))
            else if (game.drawnCard != null && !mode.mustPlay) add(Choice("keep", "نگه دار"))
        }
    }

    override fun view(seat: Int) = Scene(
        "روی زمین  ${game.topCard.label()}  ·  رنگ ${game.currentColor?.fa ?: "؟"}  " +
            if (game.direction == 1) "↻" else "↺",
        options(seat, ::choices), game.hands[seat].map { it.label() },
        game.hands.mapIndexed { i, hand -> "${i+1} · ${hand.size} برگ" },
        ability=game.status(seat),colors = game.hands[seat], top = game.topCard, pendingDraw = game.pendingDraw,
        unoScores = game.totals, unoGain = game.roundScores.orEmpty(), unoRound = game.roundNumber,
    )

    override fun apply(key: String, input: String) {
        game = when {
            key.startsWith("swap/") -> UnoEngine.chooseSwap(game, key.substringAfter("/").toInt())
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
        lastPlays = emptyList()
        val penaltyMs = game.penalty?.pauseMillis ?: 0
        breakMillis = when {
            game.phase == UnoPhase.ROUND_OVER -> {
                lastPlays = List(count) { breakView(it) }
                game = UnoEngine.newRound(game,shuffle)
                maxOf(2300,penaltyMs) + 4000 + openingMillis
            }
            game.matchWinner != null -> maxOf(2300,penaltyMs)
            else -> penaltyMs
        }
    }

    override fun breakView(seat: Int) = view(seat).copy(
        moves = emptyList(), unoPenalty = game.penalty,
        transition = if (game.penalty == null) "آخرین برگ" else "پخش کارت‌های جریمه",
    )
    override fun bot(): Pair<String, String> {
        if (game.phase == UnoPhase.CHOOSE_SWAP) return "swap/${UnoBot.chooseSwapTarget(game,turn)}" to ""
        if (game.phase != UnoPhase.PLAYING) return super.bot()
        val card = (if (game.pendingDraw > 0) UnoBot.chooseStack(game,turn,shuffle)
            else UnoBot.choosePlay(game, turn, shuffle)) ?: return super.bot()
        val key = if (card.isWild) "${card.id}:${UnoBot.pickColor(game.hands[turn],shuffle).name}" else card.id.toString()
        return key to ""
    }
}
