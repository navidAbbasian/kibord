package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.games.backgammon.engine.*
import com.navidabbasian.kibord.games.dooz.engine.*
import com.navidabbasian.kibord.games.ludo.engine.*
import com.navidabbasian.kibord.protocol.*
import java.security.SecureRandom
import kotlin.random.asKotlinRandom

internal val shuffle = SecureRandom().asKotlinRandom()

internal abstract class Round {
    open val breakMillis get() = 0
    open fun competing(seat: Int) = true
    abstract val turn: Int
    abstract val winners: List<Int>?
    open fun continuesTurn(key: String) = false
    abstract fun view(seat: Int): Scene
    open fun breakView(seat: Int) = view(seat)
    open fun pausedScene(seat: Int, remaining: Int) = breakView(seat)
    abstract fun apply(key: String, input: String)
    open fun bot(): Pair<String, String> = view(turn).moves.first().key to ""
    fun act(seat: Int, key: String, input: String = "") {
        require(winners == null && turn == seat)
        require(view(seat).moves.any { it.key == key })
        apply(key, input)
    }
    open fun practiceBot() = bot()
    fun stepBot(practice: Boolean = false): String {
        val (key, input) = if (practice) practiceBot() else bot()
        act(turn, key, if (key == "roll") FairRoll.nonce() else input)
        return key
    }
    protected fun options(seat: Int, produce: () -> List<Choice>) =
        if (seat == turn && winners == null) produce() else emptyList()
}

internal fun round(kind: GameKind, names: List<String>, variant: GameVariant = GameVariant.DEFAULT,
                   goal: Int = kind.defaultGoal(names.size)): Round {
    require(variant.fits(names.size) && variant in kind.variants && names.size in kind.sizes && goal in kind.goals(names.size))
    return when (kind) {
        GameKind.DOOZ -> GridRound(goal)
        GameKind.BACKGAMMON -> BackgammonRound(when (variant) {
            GameVariant.DUTCH -> BgRules.DUTCH
            GameVariant.HYPER -> BgRules.HYPER
            GameVariant.IRANI -> BgRules.IRANI
            else -> BgRules.STANDARD
        },goal)
        GameKind.LUDO -> LudoRound(names, LudoRules(
            tripleSixLosesTurn = variant != GameVariant.UNLIMITED_SIX && variant != GameVariant.SAFE_UNLIMITED,
            safeStartSquares = variant == GameVariant.SAFE_START || variant == GameVariant.SAFE_UNLIMITED,
        ))
        GameKind.HOKM -> HokmRound(names.size,goal)
        GameKind.HAFT -> SevenRound(names.size)
        GameKind.JARIME -> PenaltyRound(names.size,goal,when(variant) {
            GameVariant.DOUBLE_FINE -> 2
            GameVariant.TRIPLE_FINE -> 3
            else -> 1
        })
        GameKind.KHAJ -> KhajRound(names.size)
        GameKind.SHELEM -> ShelemRound(goal,variant != GameVariant.NO_BONUS)
        GameKind.UNO -> ColorRound(names.size, variant,goal)
        GameKind.NAMES -> NamesRound(names)
        GameKind.MAFIA, GameKind.SPY, GameKind.INFILTRATOR -> HiddenRound(kind, names)
    }
}

internal class GridRound(private val goal: Int = 1) : Round() {
    private var board = DoozBoard()
    private var starter = 0
    private var previous: DoozBoard? = null
    private val wins = intArrayOf(0, 0)
    override val breakMillis get() = if (previous != null) 3000 else 0
    override val turn get() = (starter + 9 - board.emptyCells.size) % 2
    override val winners get() = if (board.isOver) listOfNotNull(board.winner?.mark?.ordinal) else null
    override fun view(seat: Int) = Scene(if (seat == 0) "مهرهٔ تو ×" else "مهرهٔ تو ○", options(seat) {
        board.emptyCells.map { Choice(it.toString(), "خانهٔ ${it + 1}") }
    }, dooz = board.pattern(), table = if (goal == 1) emptyList() else
        listOf("تو ${wins[seat]}", "حریف ${wins[1-seat]}", "تا $goal برد"))

    override fun breakView(seat: Int): Scene {
        val last = requireNotNull(previous)
        val label = when (last.winner?.mark?.ordinal) {
            null -> "این دست مساوی شد"
            seat -> "این دست رو بردی"
            else -> "حریفت این دست رو برد"
        }
        return view(seat).copy(text = label, moves = emptyList(), dooz = last.pattern())
    }

    override fun apply(key: String, input: String) {
        previous = null
        board = board.place(key.toInt(), DoozMark.entries[turn])
        if (!board.isOver) return
        val winner = board.winner?.mark?.ordinal
        if (winner != null) wins[winner]++
        // A single board can end in a draw. Series reuse local play's loser-starts rule.
        if (goal == 1 || (winner != null && wins[winner] == goal)) return
        previous = board
        starter = 1 - (winner ?: starter)
        board = DoozBoard()
    }

    override fun bot() = DoozBot(shuffle).chooseMove(board, DoozMark.entries[turn], DoozDifficulty.MEDIUM).toString() to ""
}

/** Commit before seeing the roller's nonce. Only the previous secret is revealed. */
internal class Dice : DiceRoller {
    private var secret = FairRoll.nonce()
    var commitment = FairRoll.commit(secret)
        private set
    var proof: RollProof? = null
        private set
    private var index = 0

    fun prepare(nonce: String, count: Int) {
        proof = FairRoll.reveal(secret, nonce, count)
        secret = FairRoll.nonce()
        commitment = FairRoll.commit(secret)
        index = 0
    }

    override fun roll() = requireNotNull(proof).dice[index++]
}

internal class BackgammonRound(private val rules: BgRules = BgRules.STANDARD, goal: Int = 3) : Round() {
    private val dice = Dice()
    private val engine = BgEngine(rules, dice)
    private var board = engine.createGame()
    private var match = BgMatchRules.newMatch(goal)
    override fun continuesTurn(key: String) = board.phase == BgPhase.MOVING
    override val turn get() = (match.doubleOfferedBy?.opponent ?: board.turn ?: BgPlayer.WHITE).ordinal
    override val winners get() = match.matchWinner?.let { listOf(it.ordinal) }

    override fun view(seat: Int): Scene {
        val side = if (seat == 0) "سفید" else "سیاه"
        val status = when {
            match.doubleOfferedBy != null -> "پیشنهاد کوبهٔ ${match.cubeValue * 2}"
            board.openingTie -> "تاس برابر، دوباره بریز"
            board.phase == BgPhase.OPENING_ROLL -> "تاس شروع"
            board.phase == BgPhase.ROLLING -> "نوبت تاس"
            else -> "تاس باقی‌مانده  " + board.remainingDice.joinToString(" و ")
        }
        val text = "تو $side  ·  سفید ${match.scoreWhite}  ·  سیاه ${match.scoreBlack}  ·  تا ${match.length}\n$status"
        return Scene(text, options(seat) {
            when {
                match.doubleOfferedBy != null -> listOf(Choice("take", "قبول کوبه"), Choice("drop", "واگذاری دست"))
                board.phase == BgPhase.MOVING -> engine.legalMoves(board).mapIndexed { i,m ->
                    val player = requireNotNull(board.turn)
                    val from = if (m.from == BgMove.ENTRY) 25 else relToAbs(player, m.from)
                    val to = if (m.to == BgMove.OFF) 0 else relToAbs(player, m.to)
                    val a = if (from == 25) "ورود" else from.toString()
                    val b = if (to == 0) "خروج" else to.toString()
                    Choice(i.toString(), "$a به $b · تاس ${m.die}", from, to)
                }
                else -> buildList {
                    add(Choice("roll", "تاس بریز"))
                    if (rules.usesCube && board.phase == BgPhase.ROLLING && BgMatchRules.canDouble(match, BgPlayer.entries[turn]))
                        add(Choice("double", "کوبه ×${match.cubeValue * 2}"))
                }
            }
        }, bg = board, cube = match, proof = dice.proof, commitment = dice.commitment)
    }

    override fun apply(key: String, input: String) {
        when (key) {
            "roll" -> {
                dice.prepare(input, 2)
                board = if (board.phase == BgPhase.OPENING_ROLL) engine.rollOpening(board) else engine.rollTurn(board)
            }
            "double" -> match = BgMatchRules.offerDouble(match, BgPlayer.entries[turn])
            "take" -> match = BgMatchRules.takeDouble(match)
            "drop" -> {
                val (end, tally) = BgMatchRules.dropDouble(match, board)
                board = end
                match = tally
            }
            else -> {
                board = engine.applyMove(board, engine.legalMoves(board)[key.toInt()])
                board.winner?.let { match = BgMatchRules.recordGameResult(match, it, board.resultScore, BgGameEnd.BEAR_OFF) }
            }
        }
        if (board.phase == BgPhase.MOVING && !engine.hasAnyMove(board)) board = engine.endTurn(board)
        if (board.winner != null && match.matchWinner == null) {
            board = engine.createGame()
            match = BgMatchRules.beginGame(match)
        }
    }

    override fun bot(): Pair<String, String> {
        if (board.phase != BgPhase.MOVING) return super.bot()
        val moves = engine.legalMoves(board)
        return moves.indices.maxBy { i ->
            val m = moves[i]
            val side = requireNotNull(board.turn)
            val build = m.to != 0 && board.pointOf(side, m.to).let { it.owner == side && it.count == 1 }
            val breakPair = m.from != 25 && board.pointOf(side, m.from).count == 2
            (if (m.to == 0) 90 else 0) + (if (build) 35 else 0) -
                (if (breakPair) 30 else 0) + m.from + if (m.hit) 2 else 0
        }.toString() to ""
    }
}

internal class LudoRound(names: List<String>, rules: LudoRules = LudoRules()) : Round() {
    private val colors = if (names.size == 2) listOf(LudoColor.RED, LudoColor.YELLOW)
        else LudoColor.entries.take(names.size)
    private val dice = Dice()
    private var game = LudoEngine.newGame(LudoColor.entries.map { color ->
        val i = colors.indexOf(color)
        LudoSeat(color, if (i < 0) LudoSeatKind.EMPTY else LudoSeatKind.HUMAN, names.getOrNull(i).orEmpty())
    }, rules)
    override fun continuesTurn(key: String) = key == "roll" && game.phase != LudoPhase.ROLLING
    override val turn get() = colors.indexOf(game.turn)
    override val winners get() = game.finished.firstOrNull()?.let { listOf(colors.indexOf(it)) }
    override fun view(seat: Int) = Scene(
        "مهرهٔ تو ${colors[seat].persianName}  ·  مقصد ${game.inGoal(colors[seat])} از ۴" +
            (dice.proof?.let { "  ·  تاس ${it.dice.single()}" } ?: ""),
        options(seat) {
            if (game.phase == LudoPhase.ROLLING) listOf(Choice("roll", "تاس بریز"))
            else LudoEngine.legalMoves(game).map { Choice(it.token.toString(), "مهرهٔ ${it.token + 1}") }
        }, ludo = game, proof = dice.proof, commitment = dice.commitment,
    )
    override fun apply(key: String, input: String) {
        if (key == "roll") {
            dice.prepare(input, 1)
            game = LudoEngine.roll(game, dice.roll())
            if (game.phase == LudoPhase.PASSING) game = LudoEngine.endTurn(game)
        } else game = LudoEngine.applyMove(game, LudoEngine.legalMoves(game).first { it.token.toString() == key })
    }
    override fun bot() = if (game.phase == LudoPhase.ROLLING) super.bot()
        else LudoBot.choose(game, LudoEngine.legalMoves(game), shuffle)!!.token.toString() to ""
}
