package com.navidabbasian.kibord.games.uno.engine

import kotlin.random.Random

/**
 * موتور خالص اونو: ساخت دسته، قانون‌سنجی، ماشین نوبت/جهت، اثر برگ‌ها
 * (رد شدن، برعکس، ‎+۲/+۴، هفت-صفر، انباشت بی‌رحم) و امتیازشماری.
 * همه‌ی توابع تغییرناپذیرند و روی حرکت غیرقانونی استثنا می‌اندازند.
 */
object UnoEngine {

    // ------------------------------------------------------------------
    // دسته و شروع
    // ------------------------------------------------------------------

    /** دسته‌ی استاندارد ۱۰۸تایی با شناسه‌های یکتا */
    fun buildDeck(): List<UnoCard> {
        val cards = mutableListOf<UnoCard>()
        var id = 0
        for (color in UnoColor.entries) {
            cards += UnoCard(id++, UnoKind.NUMBER, color, 0)
            for (n in 1..9) {
                repeat(2) { cards += UnoCard(id++, UnoKind.NUMBER, color, n) }
            }
            repeat(2) { cards += UnoCard(id++, UnoKind.SKIP, color) }
            repeat(2) { cards += UnoCard(id++, UnoKind.REVERSE, color) }
            repeat(2) { cards += UnoCard(id++, UnoKind.DRAW_TWO, color) }
        }
        repeat(4) { cards += UnoCard(id++, UnoKind.WILD, null) }
        repeat(4) { cards += UnoCard(id++, UnoKind.WILD_DRAW_FOUR, null) }
        return cards
    }

    /** مسابقه‌ی تازه از تنظیمات */
    fun newMatch(settings: UnoSettings, random: Random): UnoState {
        require(settings.mode!=UnoMode.RELAY || settings.players==4)
        return deal(settings, List(settings.players) { 0 }, roundNumber = 1, random = random)
    }

    /** دست بعدی با حفظ جمع امتیازها */
    fun newRound(state: UnoState, random: Random): UnoState {
        require(state.phase == UnoPhase.ROUND_OVER) { "دست هنوز تمام نشده" }
        return deal(state.settings, state.totals, state.roundNumber + 1, random)
    }

    private fun deal(settings: UnoSettings, totals: List<Int>, roundNumber: Int, random: Random): UnoState {
        while (true) {
            val special=when(settings.mode) {
                UnoMode.ECLIPSE -> UnoKind.SHIFT
                UnoMode.SPARK -> UnoKind.BATTERY
                UnoMode.RELAY -> UnoKind.ASSIST
                else -> null
            }
            val deck = buildDeck().map {
                if(special!=null && it.kind==UnoKind.NUMBER && it.number==9)
                    it.copy(kind=special,number=-1) else it
            }.shuffled(random).toMutableList()
            val hands = List(settings.players) { seat ->
                List(UnoRules.HAND_SIZE) { i -> deck[seat * UnoRules.HAND_SIZE + i] }
            }
            repeat(settings.players * UnoRules.HAND_SIZE) { deck.removeAt(0) }
            val start = deck.removeAt(0)
            // ‎+۴ نمی‌تواند برگ شروع باشد: کل دسته دوباره بر می‌خورد
            if (start.kind == UnoKind.WILD_DRAW_FOUR || start.kind==special) continue

            // نفر اول: هر دست یک صندلی می‌چرخد
            val first = (roundNumber - 1).mod(settings.players)
            var state = UnoState(
                settings = settings,
                hands = hands,
                drawPile = deck,
                discard = listOf(start),
                currentColor = start.color,
                turn = first,
                totals = totals,
                roundNumber = roundNumber,
            )
            // قوانین برگ شروع
            state = when (start.kind) {
                UnoKind.WILD -> state.copy(phase = UnoPhase.CHOOSE_COLOR, currentColor = null)
                UnoKind.SKIP -> state.copy(turn = state.nextSeat(first))
                UnoKind.REVERSE ->
                    if (settings.players == 2) {
                        // در دونفره برعکس مثل رد شدن است
                        state.copy(direction = -1, turn = state.nextSeat(first))
                    } else {
                        val flipped = state.copy(direction = -1)
                        flipped.copy(turn = flipped.nextSeat(first))
                    }
                UnoKind.DRAW_TWO -> {
                    val (drawn, pile, disc) = draw(state.drawPile, state.discard, 2)
                    state.copy(
                        hands = state.hands.replace(first, state.hands[first] + drawn),
                        penalty = UnoPenalty(first, drawn.size, opening = true),
                        drawPile = pile,
                        discard = disc,
                        turn = state.nextSeat(first),
                    )
                }
                else -> state
            }
            return state
        }
    }

    /** انتخاب رنگ برای برگ شروعِ «عوض رنگ» */
    fun chooseStartColor(state: UnoState, color: UnoColor): UnoState {
        require(state.phase == UnoPhase.CHOOSE_COLOR) { "الان وقت انتخاب رنگ شروع نیست" }
        return state.copy(phase = UnoPhase.PLAYING, currentColor = color)
    }

    // ------------------------------------------------------------------
    // قانون‌سنجی
    // ------------------------------------------------------------------

    /** آیا این برگ الان برای این صندلی قابل بازی است؟ */
    fun isLegal(state: UnoState, seat: Int, card: UnoCard): Boolean {
        val hand = state.hands[seat]
        // In mixed stacks either penalty may counter the other, regardless of color.
        if (state.pendingDraw > 0) {
            if (state.settings.mode == UnoMode.MIXED_STACK)
                return card.kind == UnoKind.DRAW_TWO || card.kind == UnoKind.WILD_DRAW_FOUR
            if (state.settings.mode != UnoMode.MERCILESS) return false
            if (card.kind != state.chainKind) return false
            if (card.kind == UnoKind.WILD_DRAW_FOUR && !noCurrentColorInHand(state, hand)) return false
            return true
        }
        if(card.kind==UnoKind.BATTERY && state.energy[seat]==2) return true
        val top = state.topCard
        return when (card.kind) {
            UnoKind.WILD -> true
            // ‎+۴ فقط وقتی قانونی است که از رنگ فعال چیزی در دست نباشد
            UnoKind.WILD_DRAW_FOUR -> noCurrentColorInHand(state, hand)
            UnoKind.NUMBER ->
                card.color == state.currentColor ||
                    (top.kind == UnoKind.NUMBER && card.number == top.number)
            else -> card.color == state.currentColor || card.kind == top.kind
        }
    }

    private fun noCurrentColorInHand(state: UnoState, hand: List<UnoCard>): Boolean =
        hand.none { !it.isWild && it.color == state.currentColor }

    /** همه‌ی برگ‌های قابل بازی صندلی در این لحظه */
    fun legalPlays(state: UnoState, seat: Int): List<UnoCard> {
        if (state.phase != UnoPhase.PLAYING || state.turn != seat) return emptyList()
        if (state.drawnCard != null) {
            // بعد از کشیدن فقط همان برگ کشیده قابل بازی است
            return if (isLegal(state, seat, state.drawnCard)) listOf(state.drawnCard) else emptyList()
        }
        return state.hands[seat].filter { isLegal(state, seat, it) }
    }

    // ------------------------------------------------------------------
    // حرکت‌ها
    // ------------------------------------------------------------------

    /** بازی یک برگ از دست؛ وایلدها `chosenColor` می‌خواهند */
    fun playCard(state: UnoState, seat: Int, card: UnoCard, chosenColor: UnoColor? = null): UnoState {
        require(state.phase == UnoPhase.PLAYING) { "الان وقت بازی نیست" }
        require(state.turn == seat) { "نوبت این صندلی نیست" }
        require(state.drawnCard == null) { "اول تکلیف برگ کشیده را روشن کن" }
        require(card in state.hands[seat]) { "این برگ در دست نیست" }
        require(isLegal(state, seat, card)) { "این برگ الان قانونی نیست" }
        if (card.isWild) require(chosenColor != null) { "برای وایلد باید رنگ انتخاب شود" }
        return applyPlay(state, seat, card, chosenColor)
    }

    fun canDraw(state: UnoState, seat: Int): Boolean =
        state.phase == UnoPhase.PLAYING && state.turn == seat && state.pendingDraw == 0 &&
            state.drawnCard == null && (!state.settings.mode.mustPlay || legalPlays(state, seat).isEmpty())

    fun drawCard(state: UnoState, seat: Int): UnoState {
        require(canDraw(state, seat)) { "الان نمی‌تونی کارت بکشی" }
        var next = state.copy(penalty = null)
        do {
            val (drawn, pile, disc) = draw(next.drawPile, next.discard, 1)
            val card = drawn.firstOrNull() ?: break
            next = next.copy(hands = next.hands.replace(seat, next.hands[seat] + card),
                drawPile = pile, discard = disc)
            if (isLegal(next, seat, card)) return next.copy(drawnCard = card)
        } while (state.settings.mode == UnoMode.DRAW_UNTIL)
        return next.copy(turn = next.nextSeat(seat))
    }

    /** برگ تازه‌کشیده را همین حالا بازی کن */
    fun playDrawn(state: UnoState, chosenColor: UnoColor? = null): UnoState {
        val card = requireNotNull(state.drawnCard) { "برگ کشیده‌ای در کار نیست" }
        val seat = state.turn
        require(isLegal(state, seat, card)) { "برگ کشیده قانونی نیست" }
        if (card.isWild) require(chosenColor != null) { "برای وایلد باید رنگ انتخاب شود" }
        return applyPlay(state.copy(drawnCard = null), seat, card, chosenColor)
    }

    /** برگ تازه‌کشیده را نگه دار؛ نوبت می‌گذرد */
    fun keepDrawn(state: UnoState): UnoState {
        require(!state.settings.mode.mustPlay) { "کارت تازه رو بازی کن" }
        requireNotNull(state.drawnCard) { "برگ کشیده‌ای در کار نیست" }
        return state.copy(drawnCard = null, turn = state.nextSeat(state.turn))
    }

    /** جریمه‌ی انباشته را بکش و نوبت را بده (کشنده نوبتش می‌سوزد) */
    fun resolvePendingDraw(state: UnoState): UnoState {
        require(state.phase == UnoPhase.PLAYING) { "الان وقت کشیدن جریمه نیست" }
        require(state.pendingDraw > 0) { "جریمه‌ای انباشته نیست" }
        val seat = state.turn
        val (drawn, pile, disc) = draw(state.drawPile, state.discard, state.pendingDraw)
        return state.copy(
            hands = state.hands.replace(seat, state.hands[seat] + drawn),
            penalty = UnoPenalty(seat, drawn.size),
            drawPile = pile,
            discard = disc,
            pendingDraw = 0,
            chainKind = null,
            turn = state.nextSeat(seat),
        )
    }

    /** انتخاب هم‌بازی برای تعویض دست بعد از ۷ (فقط هفت-صفر) */
    fun chooseSwap(state: UnoState, target: Int): UnoState {
        require(state.phase == UnoPhase.CHOOSE_SWAP) { "الان وقت تعویض دست نیست" }
        val seat = requireNotNull(state.swapSeat)
        require(target != seat && target in 0 until state.players) { "هم‌بازی نامعتبر" }
        val hands = state.hands.toMutableList()
        val mine = hands[seat]
        hands[seat] = hands[target]
        hands[target] = mine
        val afterSwap = state.copy(
            hands = hands,
            phase = UnoPhase.PLAYING,
            swapSeat = null,
        )
        return afterSwap.copy(turn = afterSwap.nextSeat(seat))
    }

    // ------------------------------------------------------------------
    // هسته‌ی اثر برگ‌ها
    // ------------------------------------------------------------------

    private fun applyPlay(state: UnoState, seat: Int, card: UnoCard, chosenColor: UnoColor?): UnoState {
        val hands = state.hands.replace(seat, state.hands[seat] - card)
        val discard = state.discard + card
        val color = chosenColor ?: card.color!!
        var direction = state.direction
        var pending = state.pendingDraw
        var chain = state.chainKind
        var steps = 1

        when (card.kind) {
            UnoKind.ASSIST -> steps=2
            UnoKind.BATTERY -> pending=if(state.energy[seat]==2) 3 else 1
            UnoKind.SKIP -> steps = 2
            UnoKind.REVERSE -> {
                direction = -direction
                // در دونفره برعکس مثل رد شدن است: نوبت به خود بازیکن برمی‌گردد
                if (state.players == 2) steps = 2
            }
            UnoKind.DRAW_TWO -> {
                pending += if(state.night) 3 else 2
                chain = UnoKind.DRAW_TWO
            }
            UnoKind.WILD_DRAW_FOUR -> {
                pending += 4
                chain = UnoKind.WILD_DRAW_FOUR
            }
            else -> Unit
        }

        var next = state.copy(
            hands = hands,
            discard = discard,
            currentColor = color,
            direction = direction,
            penalty = null,
            pendingDraw = pending,
            chainKind = chain,
        )

        if(card.kind==UnoKind.SHIFT) {
            fun flip(c:UnoCard):UnoCard {
                val hue=c.color ?: return c
                return c.copy(color=UnoColor.entries[(hue.ordinal+2)%4],
                    number=if(c.kind==UnoKind.NUMBER) 9-c.number else c.number)
            }
            next=next.copy(night=!state.night,hands=hands.map { it.map(::flip) },
                drawPile=next.drawPile.map(::flip),discard=discard.map(::flip),
                currentColor=flip(card).color)
        }
        if(state.settings.mode==UnoMode.SPARK) {
            val charge=when(card.kind) {
                UnoKind.BATTERY -> 0
                UnoKind.NUMBER -> minOf(2,state.energy[seat]+1)
                else -> state.energy[seat]
            }
            next=next.copy(energy=state.energy.replace(seat,charge))
        }

        // پایان دست: اگر برگ آخر جریمه‌دار بود، قربانی قبل از شمارش می‌کشد
        if (hands[seat].isEmpty()) {
            if (pending > 0) next = resolvePendingDraw(next.copy(turn = next.nextSeat(seat))).copy(turn = seat)
            return finishRound(next, seat)
        }

        // Only a legal counter needs a decision. A forced draw
        // settles in the same move, so the victim never receives an AFK timer.
        if (pending > 0) {
            val hit = next.copy(turn = next.nextSeat(seat))
            return if (legalPlays(hit, hit.turn).isEmpty()) resolvePendingDraw(hit) else hit
        }

        // قوانین ویژه‌ی هفت-صفر
        if (state.settings.mode == UnoMode.SEVEN_ZERO && card.kind == UnoKind.NUMBER) {
            if (card.number == 7) {
                // منتظر انتخاب هم‌بازی؛ نوبت بعد از تعویض می‌گذرد
                return next.copy(
                    phase = UnoPhase.CHOOSE_SWAP,
                    swapSeat = seat,
                )
            }
            if (card.number == 0) {
                // همه‌ی دست‌ها یک قدم در جهت بازی می‌چرخند
                val rotated = List(next.players) { i -> next.hands[next.nextSeat(i, -1)] }
                next = next.copy(hands = rotated)
            }
        }

        return next.copy(turn = next.nextSeat(seat, steps))
    }

    // ------------------------------------------------------------------
    // امتیازها
    // ------------------------------------------------------------------

    /** ارزش یک دستِ باقی‌مانده */
    fun handPoints(hand: List<UnoCard>): Int = hand.sumOf { it.points }

    private fun finishRound(state: UnoState, winner: Int): UnoState {
        val collected = state.hands.withIndex().filterNot { state.allies(it.index,winner) }.sumOf { handPoints(it.value) }
        val roundScores = List(state.players) { if (state.allies(it,winner)) collected else 0 }
        val totals = state.totals.mapIndexed { i, t -> t + roundScores[i] }
        val matchWinner = when {
            state.settings.target == 0 -> winner
            totals[winner] >= state.settings.target -> winner
            else -> null
        }
        return state.copy(
            phase = if (matchWinner != null) UnoPhase.MATCH_OVER else UnoPhase.ROUND_OVER,
            roundScores = roundScores,
            roundWinner = winner,
            matchWinner = matchWinner,
            totals = totals,
            drawnCard = null,
            swapSeat = null,
        )
    }

    // ------------------------------------------------------------------
    // ابزار
    // ------------------------------------------------------------------

    /**
     * ‎`count`‎ برگ از دسته بکش؛ اگر کم آمد، دسته‌ی رد (به‌جز برگ رو) بر می‌خورد.
     * اگر باز هم کم بود، هر چه هست می‌دهد.
     */
    private fun draw(
        drawPile: List<UnoCard>,
        discard: List<UnoCard>,
        count: Int,
    ): Triple<List<UnoCard>, List<UnoCard>, List<UnoCard>> {
        var pile = drawPile
        var disc = discard
        val taken = mutableListOf<UnoCard>()
        repeat(count) {
            if (pile.isEmpty() && disc.size > 1) {
                // بازچینش: همه‌ی ردها جز برگ رو، با ترتیب ثابت (تصادف قبلاً در بر زدن بوده)
                pile = disc.dropLast(1)
                disc = listOf(disc.last())
            }
            if (pile.isNotEmpty()) {
                taken += pile.first()
                pile = pile.drop(1)
            }
        }
        return Triple(taken, pile, disc)
    }

    private fun <T> List<T>.replace(index: Int, value: T): List<T> =
        toMutableList().also { it[index] = value }

    private operator fun List<UnoCard>.minus(card: UnoCard): List<UnoCard> =
        filterNot { it.id == card.id }
}
