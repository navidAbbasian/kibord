package com.navidabbasian.kibord.games.whoami.engine

import com.navidabbasian.kibord.core.util.sameName
import com.navidabbasian.kibord.games.whoami.model.WA_MIN_PLAYERS
import com.navidabbasian.kibord.games.whoami.model.WaPhase
import com.navidabbasian.kibord.games.whoami.model.WaSnapshot
import kotlin.random.Random

/** قوانین «من کی‌ام؟» به‌صورت توابع خالص روی [WaSnapshot] — بدون شبکه و اندروید */
object WaEngine {

    /**
     * حلقه‌ی بُرخورده: هر نفر یک هدف می‌گیرد تا برایش اسم بنویسد، و هر نفر دقیقاً
     * یک اسم می‌گیرد؛ فرد یا زوج بودنِ تعداد فرقی ندارد. کمتر از دو نفر → خالی.
     */
    fun buildTargets(names: List<String>, random: Random = Random.Default): Map<String, List<String>> {
        if (names.size < 2) return emptyMap()
        val ring = names.shuffled(random)
        val result = mutableMapOf<String, MutableList<String>>()
        ring.forEachIndexed { i, writer ->
            result.getOrPut(writer) { mutableListOf() }.add(ring[(i + 1) % ring.size])
        }
        return result
    }

    /** شروع راند: فاز نوشتن با هدف‌های تازه؛ تهی اگر بازیکنِ وصل کافی نباشد */
    fun deal(s: WaSnapshot, roundIndex: Int, resetScores: Boolean = false, random: Random = Random.Default): WaSnapshot? {
        val connected = s.connectedPlayers
        if (connected.size < WA_MIN_PLAYERS) return null
        return s.copy(
            phase = WaPhase.WRITE,
            roundIndex = roundIndex,
            players = if (resetScores) s.players.map { it.copy(totalScore = 0) } else s.players,
            targets = buildTargets(connected.map { it.name }, random),
            assignments = emptyMap(),
            questionsUsed = emptyMap(),
            guessedOrder = emptyList(),
            outPlayers = emptyList(),
        )
    }

    /** وقتی همه‌ی نویسنده‌های وصل برای هدف‌های وصلشان نوشته‌اند، شمارش معکوس شروع می‌شود */
    fun advanceWrite(s: WaSnapshot): WaSnapshot {
        if (s.phase != WaPhase.WRITE) return s
        val waiting = s.connectedPlayers.filter { w ->
            s.pendingTargetsOf(w.name).any { t -> s.player(t)?.connected == true }
        }
        return if (waiting.isEmpty() && s.assignments.isNotEmpty()) s.copy(phase = WaPhase.COUNTDOWN) else s
    }

    /** یک سوال از سهم بازیکن کم می‌شود؛ تمام‌شدن سهم بدون جواب یعنی باخت راند. تهی = نامعتبر */
    fun questionUsed(s: WaSnapshot, name: String): WaSnapshot? {
        if (s.phase != WaPhase.PLAY || !s.stillPlaying(name)) return null
        val used = s.questionsUsedOf(name) + 1
        return s.copy(
            questionsUsed = s.questionsUsed.filterKeys { !sameName(it, name) } + (name to used),
            outPlayers = if (used >= s.questionsTotal) s.outPlayers + name else s.outPlayers,
        )
    }

    /** «جواب دادم!»: هر سوالِ نپرسیده یک امتیاز (حداقل ۱). تهی = نامعتبر */
    fun markGuessed(s: WaSnapshot, name: String): WaSnapshot? {
        if (s.phase != WaPhase.PLAY || !s.stillPlaying(name)) return null
        val gained = s.questionsLeftOf(name).coerceAtLeast(1)
        return s.copy(
            guessedOrder = s.guessedOrder + name,
            players = s.players.map { p ->
                if (sameName(p.name, name)) p.copy(totalScore = p.totalScore + gained) else p
            },
        )
    }

    /** وقتی هیچ بازیکنِ وصلی هنوز وسط راند نیست، نتیجه‌ی راند */
    fun advanceRound(s: WaSnapshot): WaSnapshot {
        if (s.phase != WaPhase.PLAY) return s
        return if (s.connectedPlayers.none { s.stillPlaying(it.name) }) s.copy(phase = WaPhase.ROUND_RESULT) else s
    }
}
