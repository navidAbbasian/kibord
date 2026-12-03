package com.navidabbasian.kibord.games.mafia.engine

import com.navidabbasian.kibord.games.esmfamil.model.nameKey
import com.navidabbasian.kibord.games.esmfamil.model.sameName
import com.navidabbasian.kibord.games.mafia.model.MF_MAX_PLAYERS
import com.navidabbasian.kibord.games.mafia.model.MF_MIN_PLAYERS
import com.navidabbasian.kibord.games.mafia.model.MfPhase
import com.navidabbasian.kibord.games.mafia.model.MfPlayer
import com.navidabbasian.kibord.games.mafia.model.MfRole
import com.navidabbasian.kibord.games.mafia.model.MfSnapshot
import com.navidabbasian.kibord.games.mafia.model.MfWinner
import com.navidabbasian.kibord.games.mafia.model.mafiaCountFor
import kotlin.random.Random

/** نتیجه‌ی بررسی ورود: [error] تهی یعنی پذیرفته شد و [snapshot] وضعیت تازه است */
data class MfJoinResult(val error: String?, val snapshot: MfSnapshot)

/**
 * قوانین مافیا به‌صورت توابع خالص روی [MfSnapshot] — بدون شبکه و اندروید.
 * وی‌مدل فقط نقش میزبان، پخش و ذخیره را انجام می‌دهد. هر تابعی که «نشدنی»
 * بودنِ ورودی را اعلام می‌کند، تهی برمی‌گرداند و وضعیت را دست نمی‌زند.
 */
object MfEngine {

    fun acceptJoin(s: MfSnapshot, name: String): MfJoinResult {
        val existing = s.player(name)
        return when {
            name.isBlank() -> MfJoinResult("اسم خالی است", s)
            existing != null && !existing.connected -> MfJoinResult(
                null,
                s.copy(players = s.players.map { if (sameName(it.name, name)) it.copy(connected = true) else it }),
            )
            existing != null -> MfJoinResult("این اسم الان توی بازیه — یک اسم دیگر انتخاب کن", s)
            s.phase != MfPhase.LOBBY -> MfJoinResult("بازی شروع شده — منتظر دست بعدی باش", s)
            s.players.size >= MF_MAX_PLAYERS -> MfJoinResult("ظرفیت بازی پر است", s)
            else -> MfJoinResult(
                null,
                s.copy(players = s.players + MfPlayer(name = name, colorIndex = s.players.size)),
            )
        }
    }

    fun markDisconnected(s: MfSnapshot, name: String): MfSnapshot =
        s.copy(players = s.players.map { if (sameName(it.name, name)) it.copy(connected = false) else it })

    /** قرعه‌ی نقش‌ها و ورود به پخش نقش؛ تهی اگر بازیکنِ وصل کافی نباشد */
    fun start(s: MfSnapshot, random: Random = Random.Default): MfSnapshot? {
        val connected = s.players.filter { it.connected }
        if (connected.size < MF_MIN_PLAYERS) return null
        val mafiaCount = mafiaCountFor(connected.size)
        val roles = mutableMapOf<String, MfRole>()
        connected.shuffled(random).forEachIndexed { i, p ->
            roles[p.name] = when {
                i < mafiaCount -> MfRole.MAFIA
                i == mafiaCount -> MfRole.DOCTOR
                i == mafiaCount + 1 -> MfRole.DETECTIVE
                else -> MfRole.CITIZEN
            }
        }
        return s.copy(
            phase = MfPhase.ROLE_REVEAL,
            players = s.players.map { it.copy(alive = it.connected) },
            roles = roles,
            nightIndex = 1,
            seen = emptyList(),
            mafiaVotes = emptyMap(),
            doctorSave = "",
            detectiveCheck = "",
            lastKilled = "",
            lastSaved = false,
            dayVotes = emptyMap(),
            lastLynched = "",
            winner = MfWinner.NONE,
        )
    }

    /** «نقشم را دیدم»؛ در فازِ دیگر تهی */
    fun markSeen(s: MfSnapshot, name: String): MfSnapshot? {
        if (s.phase != MfPhase.ROLE_REVEAL) return null
        return s.copy(seen = s.seen.filterNot { sameName(it, name) } + name)
    }

    /** اگر همه‌ی زنده‌های وصل نقش‌شان را دیده‌اند، شب شروع می‌شود؛ وگرنه همان وضعیت */
    fun advanceReveal(s: MfSnapshot): MfSnapshot {
        if (s.phase != MfPhase.ROLE_REVEAL) return s
        val waiting = s.players.filter { it.alive && it.connected && !s.hasSeen(it.name) }
        return if (waiting.isEmpty()) s.copy(phase = MfPhase.NIGHT) else s
    }

    /** اقدام شبانه‌ی [actorName]؛ تهی یعنی نامعتبر (فاز، مرده، خودزنی مافیا/کارآگاه، نقش بی‌اقدام) */
    fun nightAction(s: MfSnapshot, actorName: String, target: String): MfSnapshot? {
        if (s.phase != MfPhase.NIGHT) return null
        val actor = s.player(actorName) ?: return null
        val victim = s.player(target) ?: return null
        if (!actor.alive || !victim.alive) return null
        return when (s.roleOf(actorName)) {
            MfRole.MAFIA -> {
                if (sameName(target, actorName)) return null
                s.copy(mafiaVotes = s.mafiaVotes.filterKeys { !sameName(it, actorName) } + (actorName to target))
            }
            MfRole.DOCTOR -> s.copy(doctorSave = target)
            MfRole.DETECTIVE -> {
                if (sameName(target, actorName)) return null
                s.copy(detectiveCheck = target)
            }
            else -> null
        }
    }

    /**
     * وقتی همه‌ی نقش‌های فعالِ زنده اقدام کردند شب جمع می‌شود: قربانی (بیشترین
     * رای مافیا؛ تساوی ← اولین انتخاب بین پررای‌ترین‌ها) یا نجات دکتر، و در صورت
     * برد مافیا مستقیم به پایان بازی می‌رود. تهی یعنی هنوز آماده نیست.
     */
    fun resolveNight(s: MfSnapshot): MfSnapshot? {
        if (s.phase != MfPhase.NIGHT) return null

        fun aliveConnectedWith(role: MfRole) =
            s.players.filter { it.alive && it.connected && s.roleOf(it.name) == role }

        val mafiaPending = aliveConnectedWith(MfRole.MAFIA).any { s.mafiaVoteOf(it.name) == null }
        val doctorPending = aliveConnectedWith(MfRole.DOCTOR).isNotEmpty() && s.doctorSave.isBlank()
        val detectivePending = aliveConnectedWith(MfRole.DETECTIVE).isNotEmpty() && s.detectiveCheck.isBlank()
        if (mafiaPending || doctorPending || detectivePending) return null
        if (s.mafiaVotes.isEmpty()) return null

        val tally = s.mafiaVotes.values.groupingBy { nameKey(it) }.eachCount()
        val maxVotes = tally.values.max()
        val topKeys = tally.filterValues { it == maxVotes }.keys
        val victimKey = s.mafiaVotes.values.map { nameKey(it) }.first { it in topKeys }
        val victim = s.players.firstOrNull { nameKey(it.name) == victimKey }?.name ?: return null
        val saved = s.doctorSave.isNotBlank() && sameName(s.doctorSave, victim)

        val next = s.copy(
            phase = MfPhase.DAY_ANNOUNCE,
            lastKilled = if (saved) "" else victim,
            lastSaved = saved,
            players = if (saved) s.players
            else s.players.map { if (sameName(it.name, victim)) it.copy(alive = false) else it },
        )
        val winner = computeWinner(next)
        return if (winner != MfWinner.NONE) next.copy(phase = MfPhase.GAME_OVER, winner = winner) else next
    }

    /** رای روز؛ تهی یعنی نامعتبر (فاز، رای به خود، مرده) */
    fun dayVote(s: MfSnapshot, voter: String, target: String): MfSnapshot? {
        if (s.phase != MfPhase.DAY_VOTE || sameName(voter, target)) return null
        val v = s.player(voter) ?: return null
        val t = s.player(target) ?: return null
        if (!v.alive || !t.alive) return null
        return s.copy(dayVotes = s.dayVotes.filterKeys { !sameName(it, voter) } + (voter to target))
    }

    /** وقتی همه‌ی زنده‌های وصل رای دادند: اکثریتِ نسبی اعدام می‌شود، تساوی یعنی هیچ‌کس */
    fun resolveDayVote(s: MfSnapshot): MfSnapshot? {
        if (s.phase != MfPhase.DAY_VOTE) return null
        val waiting = s.players.filter { it.alive && it.connected && s.dayVoteOf(it.name) == null }
        if (waiting.isNotEmpty()) return null

        val tally = s.dayVotes.values.groupingBy { nameKey(it) }.eachCount()
        val top = tally.maxByOrNull { it.value }
        val lynchedKey = top?.takeIf { t -> tally.count { it.value == t.value } == 1 }?.key ?: ""
        val lynched = s.players.firstOrNull { nameKey(it.name) == lynchedKey }?.name ?: ""

        return s.copy(
            phase = MfPhase.DAY_RESULT,
            lastLynched = lynched,
            players = if (lynched.isBlank()) s.players
            else s.players.map { if (sameName(it.name, lynched)) it.copy(alive = false) else it },
        )
    }

    /**
     * عکس وضعیت از دیدِ یک مهمان — هر چه نباید بداند حذف می‌شود تا با خواندن
     * ترافیک شبکه نتوان نقش‌ها را فهمید. میزبان همیشه عکس کامل را نگه می‌دارد.
     *  - نقش: فقط نقشِ خودش؛ مافیا هم‌تیمی‌هایش را هم می‌بیند؛ نقشِ کشته‌شده
     *    و اعدامیِ امروز علنی است؛ پایان بازی همه رو می‌شود.
     *  - نتیجه‌ی استعلام: فقط به خودِ کارآگاه؛ انتخاب دکتر: فقط به خودِ دکتر؛
     *    رای شبانه‌ی مافیا: فقط به مافیا.
     */
    fun viewFor(s: MfSnapshot, viewer: String): MfSnapshot {
        if (s.phase == MfPhase.GAME_OVER) return s
        val myRole = s.roleOf(viewer)
        val visible = s.roles.filter { (name, role) ->
            sameName(name, viewer) ||
                (myRole == MfRole.MAFIA && role == MfRole.MAFIA) ||
                (s.lastKilled.isNotBlank() && sameName(name, s.lastKilled)) ||
                (s.lastLynched.isNotBlank() && sameName(name, s.lastLynched)) ||
                (myRole == MfRole.DETECTIVE && s.detectiveCheck.isNotBlank() && sameName(name, s.detectiveCheck))
        }
        return s.copy(
            roles = visible,
            mafiaVotes = if (myRole == MfRole.MAFIA) s.mafiaVotes else emptyMap(),
            doctorSave = if (myRole == MfRole.DOCTOR) s.doctorSave else "",
            detectiveCheck = if (myRole == MfRole.DETECTIVE) s.detectiveCheck else "",
        )
    }

    fun computeWinner(s: MfSnapshot): MfWinner {
        val aliveMafia = s.players.count { it.alive && s.roleOf(it.name) == MfRole.MAFIA }
        val aliveOthers = s.players.count { it.alive && s.roleOf(it.name) != MfRole.MAFIA }
        return when {
            aliveMafia == 0 -> MfWinner.CITIZENS
            aliveMafia >= aliveOthers -> MfWinner.MAFIA
            else -> MfWinner.NONE
        }
    }
}
