package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.games.dooz.engine.DoozBoard
import com.navidabbasian.kibord.games.dooz.engine.DoozBot
import com.navidabbasian.kibord.games.dooz.engine.DoozDifficulty
import com.navidabbasian.kibord.games.dooz.engine.DoozMark
import com.navidabbasian.kibord.protocol.*
import kotlinx.coroutines.channels.Channel
import org.slf4j.LoggerFactory
import java.security.SecureRandom
import java.sql.SQLException
import java.util.UUID
import kotlin.math.abs
import kotlin.random.Random

/** One process owns the queues and boards. Calls run on IO, never on a Netty event loop.
 * A connection only receives immutable snapshots, so a slow socket can't stall another game.
 */
class DoozService(
    private val store: DoozStore,
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 },
    private val period: () -> Int = { season() },
    private val random: Random = Random.Default,
) {
    class Seat(val user: User) {
        val updates = Channel<DoozState>(Channel.CONFLATED)
        val id get() = user.id
        var score = DoozScore()
        var last: DoozState? = null
    }

    private data class Ticket(val since: Long, val ranked: Boolean, val room: String? = null) {
        fun view(now: Long): DoozWaiting {
            val seconds = ((now - since) / 1000).toInt()
            return DoozWaiting(ranked, seconds, minOf(400, 100 + seconds / 5 * 50), room)
        }
    }

    private class Game(val duel: Duel, now: Long) {
        val ids = listOfNotNull(duel.x.id, duel.o?.id)
        var board = DoozBoard()
        var lastCell: Int? = null
        var turn = DoozMark.X
        val misses = IntArray(2)
        var deadline = now + TURN
        var pausedAt: Long? = null
        val offline = mutableMapOf<UUID, Long>()
        val allowance = ids.associateWith { GRACE }.toMutableMap()
        var outcome: Outcome? = null
        var changes: Map<UUID, Int>? = null
        var endedAt = 0L
        val again = mutableSetOf<UUID>()

        fun mark(id: UUID) = if (id == duel.x.id) DoozMark.X else DoozMark.O
        fun place(cell: Int, now: Long) {
            board = board.place(cell, turn)
            lastCell = cell
            turn = turn.other
            deadline = now + turnBudget(misses[turn.ordinal])
        }
        fun pause(id: UUID, now: Long) {
            if (offline.isEmpty()) pausedAt = now
            offline[id] = now
        }
        fun resume(id: UUID, now: Long) {
            val start = offline.remove(id) ?: return
            allowance[id] = (allowance.getValue(id) - (now - start)).coerceAtLeast(0)
            if (offline.isEmpty()) {
                deadline += now - requireNotNull(pausedAt)
                pausedAt = null
            }
        }
        fun expires(id: UUID) = offline.getValue(id) + allowance.getValue(id)
    }

    private val log = LoggerFactory.getLogger(DoozService::class.java)
    private val seats = mutableMapOf<UUID, Seat>()
    private val tickets = linkedMapOf<UUID, Ticket>()
    private val games = mutableMapOf<UUID, Game>()
    private val codes = SecureRandom()
    private val bot = DoozBot(random)
    private var currentSeason = period()

    @Synchronized fun open(seat: Seat) {
        val now = clock()
        games[seat.id]?.let { advance(it, now) }
        seat.score = store.score(seat.id, period())
        seats.put(seat.id, seat)?.takeUnless { it === seat }?.let {
            it.updates.trySend(DoozState(error = "replaced"))
            it.updates.close()
        }
        val game = games[seat.id]
        if (game != null) {
            game.resume(seat.id, now)
            publish(game, now)
        } else emit(seat, now)
    }

    @Synchronized fun close(seat: Seat) {
        seat.updates.close()
        if (!seats.remove(seat.id, seat)) return
        tickets.remove(seat.id)
        val game = games[seat.id] ?: return
        val now = clock()
        advance(game, now)
        if (game.outcome == null) game.pause(seat.id, now)
        else game.again.remove(seat.id)
        publish(game, now)
    }

    @Synchronized fun command(seat: Seat, request: DoozRequest?) {
        val id = seat.id
        if (seats[id] !== seat) return
        val now = clock()
        val game = games[id]
        fun reject(message: String) = emit(seat, now, error = message)
        if (game != null) advance(game, now)
        try {
            when {
                request == null -> reject("پیام بازی معتبر نیست.")
                request == DoozRequest.Open -> emit(seat, now)
                game != null -> play(game, seat, request, now)
                request == DoozRequest.Cancel -> {
                    tickets.remove(id)
                    emit(seat, now)
                }
                request == DoozRequest.Bot && tickets[id]?.view(now)?.botAvailable == true ->
                    start(seat, null, false, now)
                id in tickets -> reject("اول از صف خارج شو.")
                request is DoozRequest.Queue -> {
                    if (request.ranked && seat.user.isGuest) return reject("برای بازی رتبه‌دار حساب بساز.")
                    tickets[id] = Ticket(now, request.ranked)
                    match(now)
                    if (id in tickets) emit(seat, now)
                }
                request == DoozRequest.Host -> {
                    var code: String
                    do {
                        code = buildString { repeat(6) { append(ALPHABET[codes.nextInt(ALPHABET.length)]) } }
                    } while (tickets.values.any { it.room == code })
                    tickets[id] = Ticket(now, false, code)
                    emit(seat, now)
                }
                request is DoozRequest.Join -> {
                    val host = tickets.entries.find { it.value.room == request.code.uppercase() }?.key
                    if (host == null) reject("این اتاق پیدا نشد یا بازی شروع شده.")
                    else start(seats.getValue(host), seat, false, now)
                }
                request is DoozRequest.Ranks -> emit(seat, now,
                    table = store.table(seat.user, if (request.lifetime) 0 else period()))
                else -> reject("این درخواست دیگه قابل انجام نیست.")
            }
        } catch (e: SQLException) {
            log.warn("Dooz request could not be stored", e)
            reject("سرور مشغوله. دوباره تلاش کن.")
        }
    }

    private fun play(game: Game, seat: Seat, request: DoozRequest, now: Long) {
        val id = seat.id
        val key = game.duel.id.toString()
        val mark = game.mark(id)
        fun reject() = emit(seat, now, error = "وضعیت بازی تغییر کرده. صفحه رو بررسی کن.")
        when {
            game.changes != null -> when {
                request is DoozRequest.Leave && request.id == key -> {
                    games.remove(id)
                    game.again.clear()
                    emit(seat, now)
                    publish(game, now)
                }
                request is DoozRequest.Again && request.id == key && replayable(game) -> {
                    game.again.add(id)
                    if (game.again.size == game.ids.size) {
                        val first = seats.getValue(game.duel.o?.id ?: game.duel.x.id)
                        // A chosen opponent cannot be used to farm ranked points.
                        start(first, if (game.duel.o == null) null else seats.getValue(game.duel.x.id),
                            ranked = false, now = now, swap = false)
                    } else publish(game, now)
                }
                else -> reject()
            }
            game.outcome != null -> reject()
            request is DoozRequest.Resign && request.id == key ->
                end(game, DoozEnd.RESIGN, mark.other, now)
            request is DoozRequest.Move && request.id == key &&
                game.offline.isEmpty() && game.turn == mark && request.seq == 10 - game.board.emptyCells.size &&
                game.board.canPlace(request.cell) -> {
                game.misses[mark.ordinal] = 0
                move(game, request.cell, now)
            }
            else -> reject()
        }
    }

    private fun match(now: Long) {
        for (id in tickets.keys.toList()) {
            val ticket = tickets[id] ?: continue
            if (ticket.room != null) continue
            val first = seats.getValue(id)
            val limit = ticket.view(now).window
            val other = tickets.entries.asSequence()
                .filter { (uid, t) -> uid != id && t.ranked == ticket.ranked && t.room == null }
                .map { (uid, t) -> seats.getValue(uid) to t.view(now).window }
                .map { (s, window) -> Triple(s, window, abs(first.score.elo - s.score.elo)) }
                .filter { (_, window, diff) -> !ticket.ranked || diff <= minOf(window, limit) }
                .minByOrNull { it.third }?.first ?: continue
            start(first, other, ticket.ranked, now)
        }
    }

    private fun start(a: Seat, b: Seat?, ranked: Boolean, now: Long, swap: Boolean = random.nextBoolean()) {
        val (x, o) = if (swap && b != null) b to a else a to b
        val game = Game(Duel(UUID.randomUUID(), x.user, o?.user, ranked, period()), now)
        store.start(game.duel)
        game.ids.forEach { tickets.remove(it); games[it] = game }
        publish(game, now)
    }

    @Synchronized fun tick() {
        val now = clock()
        games.values.toSet().forEach { game ->
            advance(game, now)
            if (game.changes != null && now - game.endedAt >= 300_000) {
                game.ids.filter { it !in seats }.forEach { games.remove(it, game) }
            } else if (game.outcome == null) publish(game, now, changedOnly = true)
        }
        if (period() != currentSeason) {
            seats.values.forEach { it.score = store.score(it.id, period()) }
            currentSeason = period()
        }
        match(now)
        tickets.keys.forEach { emit(seats.getValue(it), now, changedOnly = true) }
    }

    private fun move(game: Game, cell: Int, now: Long) {
        game.place(cell, now)
        if (game.duel.o == null && !game.board.isOver)
            game.place(bot.chooseMove(game.board, game.turn, DoozDifficulty.MEDIUM), now)
        when {
            game.board.isDraw -> end(game, DoozEnd.DRAW, null, now)
            game.board.isOver -> end(game, DoozEnd.LINE, game.board.winner!!.mark, now)
            else -> publish(game, now)
        }
    }

    private fun advance(game: Game, now: Long) {
        when {
            game.changes != null -> return
            game.outcome != null -> save(game, now)
            game.offline.isNotEmpty() -> {
                val absent = game.offline.keys.minBy(game::expires)
                if (now >= game.expires(absent)) end(game, DoozEnd.DISCONNECT, game.mark(absent).other, now)
            }
            now >= game.deadline -> if (++game.misses[game.turn.ordinal] == 3)
                end(game, DoozEnd.TIME, game.turn.other, now)
            else move(game, bot.chooseMove(game.board, game.turn, DoozDifficulty.MEDIUM), now)
        }
    }

    private fun end(game: Game, reason: DoozEnd, winner: DoozMark?, now: Long) {
        game.outcome = Outcome(game.board.pattern(), reason, winner?.name)
        save(game, now)
    }

    private fun save(game: Game, now: Long) {
        try {
            val changes = store.finish(game.duel, requireNotNull(game.outcome))
            val refreshed = changes.keys.filter { it in seats }.associateWith { store.score(it, period()) }
            refreshed.forEach { (id, value) -> seats.getValue(id).score = value }
            game.changes = changes
            game.endedAt = now
            publish(game, now)
        } catch (e: SQLException) {
            log.warn("Will retry Dooz settlement for {}", game.duel.id, e)
            game.ids.forEach { id -> seats[id]?.let { emit(it, now, error = "در حال ثبت نتیجه…") } }
        }
    }

    private fun replayable(game: Game) = game.ids.all { games[it] === game && it in seats }

    private fun publish(game: Game, now: Long, changedOnly: Boolean = false) {
        game.ids.filter { games[it] === game }.forEach { id ->
            seats[id]?.let { emit(it, now, changedOnly = changedOnly) }
        }
    }

    private fun emit(seat: Seat, now: Long, error: String? = null, table: DoozTable? = null, changedOnly: Boolean = false) {
        val id = seat.id
        val state = DoozState(seat.score, tickets[id]?.view(now), games[id]?.let { view(it, id, now) }, table, error)
        if (!changedOnly || state != seat.last) seat.updates.trySend(state)
        seat.last = state
    }

    private fun view(g: Game, id: UUID, now: Long): DoozMatch {
        val rival = if (id == g.duel.x.id) g.duel.o else g.duel.x
        val until = g.offline.keys.minOfOrNull(g::expires) ?: g.deadline
        val result = g.changes?.let { changes ->
            val outcome = requireNotNull(g.outcome)
            DoozResult(outcome.reason, outcome.winner, changes[id] ?: if (outcome.reason == DoozEnd.TIME && g.turn == g.mark(id)) AFK_PENALTY else null, id in g.again,
                rival?.id in g.again, replayable(g))
        }
        return DoozMatch(g.duel.id.toString(), g.duel.ranked, rival?.displayName ?: "ربات", rival == null,
            g.mark(id).name, g.turn.name, g.board.pattern(), 9 - g.board.emptyCells.size, g.lastCell,
            if (g.outcome != null) 0 else ((until - now + 999).coerceAtLeast(0) / 1000).toInt(),
            rival?.id in g.offline.keys, result)
    }

    private companion object {
        const val TURN = 30_000L
        const val GRACE = 60_000L
        const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    }
}
