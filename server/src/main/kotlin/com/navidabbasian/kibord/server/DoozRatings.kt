package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.DoozEnd
import com.navidabbasian.kibord.protocol.DoozRank
import com.navidabbasian.kibord.protocol.DoozScore
import com.navidabbasian.kibord.protocol.DoozTable
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import kotlin.math.pow
import kotlin.math.roundToInt

internal fun season(date: LocalDate = LocalDate.now(ZoneOffset.UTC)) =
    date.year * 2 + (date.monthValue - 1) / 6

internal fun DoozScore.reset(halves: Int): DoozScore =
    if (halves <= 0) this else DoozScore(1200 + ((elo - 1200) * 0.75.pow(halves)).roundToInt())

internal fun DoozScore.play(other: DoozScore, points: Double): DoozScore {
    val k = when {
        games < 20 -> 40
        elo < 1800 -> 24
        else -> 16
    }
    val expected = 1 / (1 + 10.0.pow((other.elo - elo) / 400.0))
    return DoozScore(elo + (k * (points - expected)).roundToInt(), games + 1)
}

data class Duel(val id: UUID, val x: User, val o: User?, val ranked: Boolean, val season: Int) {
    init {
        require(x.id != o?.id)
        require(!ranked || (!x.isGuest && o?.isGuest == false))
    }
}
data class Outcome(val board: String, val reason: DoozEnd, val winner: String?) {
    val xPoints get() = when (winner) { "X" -> 1.0; "O" -> 0.0; else -> 0.5 }
}

interface DoozStore {
    fun start(duel: Duel)
    fun score(id: UUID, season: Int): DoozScore
    /** Returns the same seasonal changes on a retry, even after an ambiguous commit. */
    fun finish(duel: Duel, outcome: Outcome): Map<UUID, Int>
    fun table(user: User, season: Int): DoozTable
}

internal fun settle(
    duel: Duel, outcome: Outcome,
    read: (UUID, Int) -> DoozScore, write: (UUID, Int, DoozScore) -> Unit,
): Map<UUID, Int> {
    if (!duel.ranked) return emptyMap()
    val a = duel.x.id
    val b = requireNotNull(duel.o).id
    val changes = mutableMapOf<UUID, Int>()
    for (period in listOf(duel.season, 0)) {
        val x = read(a, period)
        val o = read(b, period)
        val inactive = outcome.reason == DoozEnd.TIME
        fun DoozScore.afk() = copy(elo = elo + AFK_PENALTY, games = games + 1)
        val nextX = if (!inactive) x.play(o, outcome.xPoints) else if (outcome.winner == "X") x else x.afk()
        val nextO = if (!inactive) o.play(x, 1 - outcome.xPoints) else if (outcome.winner == "O") o else o.afk()
        write(a, period, nextX)
        write(b, period, nextO)
        if (period != 0) {
            changes[a] = nextX.elo - x.elo
            changes[b] = nextO.elo - o.elo
        }
    }
    return changes
}

/** Deterministic reference implementation for isolated server and socket tests. */
class MemoryDoozStore : DoozStore {
    private val users = mutableMapOf<UUID, User>()
    private val scores = mutableMapOf<Pair<UUID, Int>, DoozScore>()
    private val finished = mutableMapOf<UUID, Map<UUID, Int>>()

    override fun start(duel: Duel) {
        users[duel.x.id] = duel.x
        duel.o?.let { users[it.id] = it }
    }

    override fun score(id: UUID, season: Int): DoozScore {
        scores[id to season]?.let { return it }
        val prev = scores.keys.filter { it.first == id && it.second in 1 until season }
            .maxByOrNull { it.second } ?: return DoozScore()
        return scores.getValue(prev).reset(season - prev.second)
    }

    override fun finish(duel: Duel, outcome: Outcome) = finished.getOrPut(duel.id) {
        settle(duel, outcome, ::score) { id, period, value -> scores[id to period] = value }
    }

    override fun table(user: User, season: Int): DoozTable {
        val ranked = users.values.map { it to score(it.id, season) }
            .filter { it.second.games >= 10 }.sortedByDescending { it.second.elo }
        val rows = ranked.map { (player, score) ->
            DoozRank(player.displayName, score, 1 + ranked.count { it.second.elo > score.elo }, player.id == user.id)
        }
        val mine = if (user.isGuest) null else rows.find { it.self }
            ?: DoozRank(user.displayName, score(user.id, season), null, true)
        return DoozTable(season == 0, rows.take(100), mine, rows.size)
    }
}
