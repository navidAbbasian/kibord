package com.navidabbasian.kibord.games.nofoozi.engine

import com.navidabbasian.kibord.games.esmfamil.model.nameKey
import com.navidabbasian.kibord.games.esmfamil.model.sameName
import com.navidabbasian.kibord.games.nofoozi.model.NF_CITIZEN_SCORE
import com.navidabbasian.kibord.games.nofoozi.model.NF_MAX_PLAYERS
import com.navidabbasian.kibord.games.nofoozi.model.NF_MIN_PLAYERS
import com.navidabbasian.kibord.games.nofoozi.model.NF_UNDERCOVER_SCORE
import com.navidabbasian.kibord.games.nofoozi.model.NfPair
import com.navidabbasian.kibord.games.nofoozi.model.NfPhase
import com.navidabbasian.kibord.games.nofoozi.model.NfPlayer
import com.navidabbasian.kibord.games.nofoozi.model.NfSnapshot
import com.navidabbasian.kibord.games.nofoozi.model.undercoverCountFor
import kotlin.random.Random

/** نتیجه‌ی بررسی ورود: [error] تهی یعنی پذیرفته شد و [snapshot] وضعیت تازه است */
data class NfJoinResult(val error: String?, val snapshot: NfSnapshot)

/**
 * قوانین کلمه‌ی نفوذی به‌صورت توابع خالص روی [NfSnapshot] — بدون شبکه و اندروید.
 * توابعی که ورودیِ نشدنی را اعلام می‌کنند تهی برمی‌گردانند و وضعیت را دست نمی‌زنند.
 */
object NfEngine {

    fun acceptJoin(s: NfSnapshot, name: String): NfJoinResult {
        val existing = s.player(name)
        return when {
            name.isBlank() -> NfJoinResult("اسم خالی است", s)
            existing != null && !existing.connected -> NfJoinResult(
                null,
                s.copy(players = s.players.map { if (sameName(it.name, name)) it.copy(connected = true) else it }),
            )
            existing != null -> NfJoinResult("این اسم الان توی بازیه — یک اسم دیگر انتخاب کن", s)
            s.phase != NfPhase.LOBBY -> NfJoinResult("بازی شروع شده — منتظر دست بعدی باش", s)
            s.players.size >= NF_MAX_PLAYERS -> NfJoinResult("ظرفیت بازی پر است", s)
            else -> NfJoinResult(null, s.copy(players = s.players + NfPlayer(name = name, colorIndex = s.players.size)))
        }
    }

    fun markDisconnected(s: NfSnapshot, name: String): NfSnapshot =
        s.copy(players = s.players.map { if (sameName(it.name, name)) it.copy(connected = false) else it })

    fun setRounds(s: NfSnapshot, rounds: Int): NfSnapshot = s.copy(totalRounds = rounds.coerceIn(1, 10))

    /**
     * قرعه‌ی راند: جفت کلمه‌ی داده‌شده + نفوذی(های) تصادفی از بین وصل‌ها.
     * گاهی کلمه‌ها جابه‌جا می‌شوند تا از خودِ کلمه نشود نفوذی را حدس زد.
     * تهی اگر بازیکنِ وصل کافی نباشد.
     */
    fun deal(
        s: NfSnapshot,
        pair: NfPair,
        roundIndex: Int,
        resetScores: Boolean = false,
        random: Random = Random.Default,
    ): NfSnapshot? {
        val connected = s.players.filter { it.connected }
        if (connected.size < NF_MIN_PLAYERS) return null
        val undercovers = connected.shuffled(random).take(undercoverCountFor(connected.size))
        val keys = undercovers.map { nameKey(it.name) }.toSet()
        val swap = random.nextBoolean()
        val citizenWord = if (swap) pair.similar else pair.word
        val undercoverWord = if (swap) pair.word else pair.similar
        return s.copy(
            phase = NfPhase.REVEAL,
            roundIndex = roundIndex,
            players = if (resetScores) s.players.map { it.copy(totalScore = 0) } else s.players,
            words = s.players.associate { p -> p.name to if (nameKey(p.name) in keys) undercoverWord else citizenWord },
            undercoverNames = undercovers.map { it.name },
            seen = emptyList(),
            votes = emptyMap(),
            accusedName = "",
            caught = false,
        )
    }

    fun markSeen(s: NfSnapshot, name: String): NfSnapshot? {
        if (s.phase != NfPhase.REVEAL) return null
        if (s.player(name) == null) return null
        return s.copy(seen = s.seen.filterNot { sameName(it, name) } + name)
    }

    /** همه‌ی وصل‌ها کلمه‌شان را دیده‌اند ← بحث؛ وگرنه همان وضعیت */
    fun advanceReveal(s: NfSnapshot): NfSnapshot {
        if (s.phase != NfPhase.REVEAL) return s
        val waiting = s.players.filter { it.connected && !s.hasSeen(it.name) }
        return if (waiting.isEmpty()) s.copy(phase = NfPhase.DISCUSSION) else s
    }

    fun startVote(s: NfSnapshot): NfSnapshot? =
        if (s.phase == NfPhase.DISCUSSION) s.copy(phase = NfPhase.VOTE, votes = emptyMap()) else null

    /** رای؛ تهی یعنی نامعتبر (فاز، رای به خود، رای‌دهنده یا هدفِ ناشناس) */
    fun vote(s: NfSnapshot, voter: String, target: String): NfSnapshot? {
        if (s.phase != NfPhase.VOTE || sameName(voter, target)) return null
        if (s.player(voter) == null || s.player(target) == null) return null
        return s.copy(votes = s.votes.filterKeys { !sameName(it, voter) } + (voter to target))
    }

    /**
     * وقتی همه‌ی وصل‌ها رای دادند: اکثریتِ نسبی متهم است؛ تساوی یعنی نفوذی قِسِر
     * در رفت. شهروندها اگر نفوذی گرفتار شود، نفوذی اگر نشود امتیاز می‌گیرد.
     */
    fun resolveVote(s: NfSnapshot): NfSnapshot? {
        if (s.phase != NfPhase.VOTE) return null
        if (s.players.any { it.connected && s.voteOf(it.name) == null }) return null
        val tally = s.votes.values.groupingBy { nameKey(it) }.eachCount()
        val top = tally.maxByOrNull { it.value }
        val accusedKey = top?.takeIf { t -> tally.count { it.value == t.value } == 1 }?.key ?: ""
        val accused = s.players.firstOrNull { nameKey(it.name) == accusedKey }?.name ?: ""
        val caught = accused.isNotBlank() && s.isUndercover(accused)
        return s.copy(
            phase = NfPhase.ROUND_RESULT,
            accusedName = accused,
            caught = caught,
            players = s.players.map { p ->
                val under = s.isUndercover(p.name)
                val gain = when {
                    caught && !under -> NF_CITIZEN_SCORE
                    !caught && under -> NF_UNDERCOVER_SCORE
                    else -> 0
                }
                p.copy(totalScore = p.totalScore + gain)
            },
        )
    }

    /** راند بعد یا (بعد از آخرین راند) پایان بازی؛ [nextPair] فقط برای راند بعد خوانده می‌شود */
    fun nextRound(s: NfSnapshot, nextPair: () -> NfPair?, random: Random = Random.Default): NfSnapshot? {
        if (s.phase != NfPhase.ROUND_RESULT) return null
        if (s.roundIndex >= s.totalRounds) return s.copy(phase = NfPhase.GAME_OVER)
        return deal(s, nextPair() ?: return null, s.roundIndex + 1, random = random)
    }

    fun playAgain(s: NfSnapshot): NfSnapshot = s.copy(
        phase = NfPhase.LOBBY,
        roundIndex = 0,
        words = emptyMap(),
        undercoverNames = emptyList(),
        seen = emptyList(),
        votes = emptyMap(),
        accusedName = "",
        caught = false,
        players = s.players.map { it.copy(totalScore = 0) },
    )

    fun winners(s: NfSnapshot): List<NfPlayer> {
        val max = s.players.maxOfOrNull { it.totalScore } ?: return emptyList()
        return s.players.filter { it.totalScore == max }
    }

    /**
     * عکس وضعیت از دیدِ یک مهمان: تا پایانِ رای‌گیری فقط کلمه‌ی خودش؛ هویت
     * نفوذی‌ها و کلمه‌ی بقیه از شبکه رد نمی‌شود. نتیجه‌ی راند و پایان بازی همه‌چیز را رو می‌کند.
     */
    fun viewFor(s: NfSnapshot, viewer: String): NfSnapshot {
        if (s.phase == NfPhase.ROUND_RESULT || s.phase == NfPhase.GAME_OVER) return s
        return s.copy(
            words = s.words.filter { sameName(it.key, viewer) },
            undercoverNames = emptyList(),
        )
    }
}
