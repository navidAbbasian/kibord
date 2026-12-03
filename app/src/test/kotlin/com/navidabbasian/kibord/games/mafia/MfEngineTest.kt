package com.navidabbasian.kibord.games.mafia

import com.navidabbasian.kibord.games.mafia.engine.MfEngine
import com.navidabbasian.kibord.games.mafia.model.MF_MAX_PLAYERS
import com.navidabbasian.kibord.games.mafia.model.MfPhase
import com.navidabbasian.kibord.games.mafia.model.MfPlayer
import com.navidabbasian.kibord.games.mafia.model.MfRole
import com.navidabbasian.kibord.games.mafia.model.MfSnapshot
import com.navidabbasian.kibord.games.mafia.model.MfWinner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MfEngineTest {

    private fun lobby(n: Int) = MfSnapshot(
        players = (1..n).map { MfPlayer("p$it", it - 1) },
        hostName = "p1",
    )

    /** ۵ نفره با نقش ثابت: p1 مافیا، p2 دکتر، p3 کارآگاه، p4 و p5 شهروند */
    private fun night(phase: MfPhase = MfPhase.NIGHT) = lobby(5).copy(
        phase = phase,
        roles = mapOf(
            "p1" to MfRole.MAFIA, "p2" to MfRole.DOCTOR, "p3" to MfRole.DETECTIVE,
            "p4" to MfRole.CITIZEN, "p5" to MfRole.CITIZEN,
        ),
        nightIndex = 1,
    )

    // ---------- ورود ----------
    @Test fun joinRejectsBlankDuplicateLateAndFull() {
        assertEquals("اسم خالی است", MfEngine.acceptJoin(lobby(2), " ").error)
        assertNotNull(MfEngine.acceptJoin(lobby(2), "p1").error)
        assertNotNull(MfEngine.acceptJoin(lobby(2).copy(phase = MfPhase.NIGHT), "new").error)
        assertEquals("ظرفیت بازی پر است", MfEngine.acceptJoin(lobby(MF_MAX_PLAYERS), "new").error)
    }

    @Test fun joinAddsPlayerWithNextColor() {
        val r = MfEngine.acceptJoin(lobby(2), "new")
        assertNull(r.error)
        assertEquals(3, r.snapshot.players.size)
        assertEquals(2, r.snapshot.players.last().colorIndex)
    }

    @Test fun disconnectedPlayerCanRejoinEvenMidGame() {
        val s = MfEngine.markDisconnected(night(), "p4")
        assertFalse(s.player("p4")!!.connected)
        val r = MfEngine.acceptJoin(s, "p4")
        assertNull(r.error)
        assertTrue(r.snapshot.player("p4")!!.connected)
    }

    // ---------- شروع ----------
    @Test fun startNeedsMinimumConnectedPlayers() {
        assertNull(MfEngine.start(lobby(4)))
        val disconnected = MfEngine.markDisconnected(lobby(5), "p5")
        assertNull(MfEngine.start(disconnected))
    }

    @Test fun startAssignsExpectedRoleCounts() {
        for ((n, mafia) in listOf(5 to 1, 6 to 1, 7 to 2, 8 to 2)) {
            val s = MfEngine.start(lobby(n), Random(n))!!
            assertEquals(MfPhase.ROLE_REVEAL, s.phase)
            val counts = s.roles.values.groupingBy { it }.eachCount()
            assertEquals(mafia, counts[MfRole.MAFIA])
            assertEquals(1, counts[MfRole.DOCTOR])
            assertEquals(1, counts[MfRole.DETECTIVE])
            assertEquals(n - mafia - 2, counts[MfRole.CITIZEN] ?: 0)
            assertEquals(n, s.roles.size)
        }
    }

    @Test fun startSkipsDisconnectedPlayers() {
        val s = MfEngine.start(MfEngine.markDisconnected(lobby(6), "p6"), Random(1))!!
        assertFalse("p6" in s.roles)
        assertFalse(s.player("p6")!!.alive)
    }

    // ---------- پخش نقش ----------
    @Test fun revealAdvancesOnlyWhenEveryoneSeen() {
        var s = MfEngine.start(lobby(5), Random(1))!!
        for (p in listOf("p1", "p2", "p3", "p4")) {
            s = MfEngine.advanceReveal(MfEngine.markSeen(s, p)!!)
            assertEquals(MfPhase.ROLE_REVEAL, s.phase)
        }
        s = MfEngine.advanceReveal(MfEngine.markSeen(s, "p5")!!)
        assertEquals(MfPhase.NIGHT, s.phase)
    }

    @Test fun disconnectedPlayerDoesNotBlockReveal() {
        var s = MfEngine.start(lobby(5), Random(1))!!
        for (p in listOf("p1", "p2", "p3", "p4")) s = MfEngine.markSeen(s, p)!!
        s = MfEngine.advanceReveal(MfEngine.markDisconnected(s, "p5"))
        assertEquals(MfPhase.NIGHT, s.phase)
    }

    @Test fun markSeenOutsideRevealIsIgnored() {
        assertNull(MfEngine.markSeen(night(), "p1"))
    }

    // ---------- شب ----------
    @Test fun nightActionValidation() {
        val s = night()
        assertNull("mafia cannot target self", MfEngine.nightAction(s, "p1", "p1"))
        assertNull("detective cannot target self", MfEngine.nightAction(s, "p3", "p3"))
        assertNull("citizen has no action", MfEngine.nightAction(s, "p4", "p5"))
        assertNull("unknown target", MfEngine.nightAction(s, "p1", "ghost"))
        assertNull("wrong phase", MfEngine.nightAction(s.copy(phase = MfPhase.DAY_VOTE), "p1", "p4"))
        val dead = s.copy(players = s.players.map { if (it.name == "p1") it.copy(alive = false) else it })
        assertNull("dead actor", MfEngine.nightAction(dead, "p1", "p4"))
        assertNotNull("doctor may save self", MfEngine.nightAction(s, "p2", "p2"))
    }

    @Test fun nightWaitsForAllActiveRoles() {
        var s = night()
        s = MfEngine.nightAction(s, "p1", "p4")!!
        assertNull(MfEngine.resolveNight(s))
        s = MfEngine.nightAction(s, "p2", "p5")!!
        assertNull(MfEngine.resolveNight(s))
        s = MfEngine.nightAction(s, "p3", "p1")!!
        assertNotNull(MfEngine.resolveNight(s))
    }

    @Test fun mafiaKillsVictimWhenDoctorSavesSomeoneElse() {
        var s = night()
        s = MfEngine.nightAction(s, "p1", "p4")!!
        s = MfEngine.nightAction(s, "p2", "p5")!!
        s = MfEngine.nightAction(s, "p3", "p1")!!
        val r = MfEngine.resolveNight(s)!!
        assertEquals(MfPhase.DAY_ANNOUNCE, r.phase)
        assertEquals("p4", r.lastKilled)
        assertFalse(r.lastSaved)
        assertFalse(r.player("p4")!!.alive)
    }

    @Test fun doctorSaveCancelsKill() {
        var s = night()
        s = MfEngine.nightAction(s, "p1", "p4")!!
        s = MfEngine.nightAction(s, "p2", "p4")!!
        s = MfEngine.nightAction(s, "p3", "p1")!!
        val r = MfEngine.resolveNight(s)!!
        assertEquals("", r.lastKilled)
        assertTrue(r.lastSaved)
        assertTrue(r.player("p4")!!.alive)
    }

    @Test fun mafiaTieGoesToFirstChoice() {
        // ۷ نفره با دو مافیا که روی دو هدف مختلف رای می‌دهند
        val base = lobby(7).copy(
            phase = MfPhase.NIGHT,
            roles = mapOf(
                "p1" to MfRole.MAFIA, "p2" to MfRole.MAFIA, "p3" to MfRole.DOCTOR, "p4" to MfRole.DETECTIVE,
                "p5" to MfRole.CITIZEN, "p6" to MfRole.CITIZEN, "p7" to MfRole.CITIZEN,
            ),
        )
        var s = MfEngine.nightAction(base, "p1", "p5")!!
        s = MfEngine.nightAction(s, "p2", "p6")!!
        s = MfEngine.nightAction(s, "p3", "p3")!!
        s = MfEngine.nightAction(s, "p4", "p1")!!
        assertEquals("p5", MfEngine.resolveNight(s)!!.lastKilled)
    }

    @Test fun mafiaWinningByKillEndsGameImmediately() {
        // ۳ نفر زنده: مافیا + دکتر + شهروند؛ مافیا یکی را بکشد → ۱ مافیا در برابر ۱ نفر
        val s0 = night().copy(
            players = night().players.map { if (it.name in setOf("p3", "p5")) it.copy(alive = false) else it },
        )
        var s = MfEngine.nightAction(s0, "p1", "p4")!!
        s = MfEngine.nightAction(s, "p2", "p2")!!
        s = s.copy(detectiveCheck = "p1") // کارآگاه مرده است؛ شرط انتظار نباید بلاک کند
        val r = MfEngine.resolveNight(s)!!
        assertEquals(MfPhase.GAME_OVER, r.phase)
        assertEquals(MfWinner.MAFIA, r.winner)
    }

    // ---------- روز ----------
    private fun day() = night(MfPhase.DAY_VOTE)

    @Test fun dayVoteValidation() {
        val s = day()
        assertNull(MfEngine.dayVote(s, "p1", "p1"))
        assertNull(MfEngine.dayVote(s, "p1", "ghost"))
        assertNull(MfEngine.dayVote(night(), "p1", "p2"))
        val dead = s.copy(players = s.players.map { if (it.name == "p4") it.copy(alive = false) else it })
        assertNull(MfEngine.dayVote(dead, "p4", "p1"))
        assertNull(MfEngine.dayVote(dead, "p1", "p4"))
    }

    @Test fun revotingReplacesPreviousVote() {
        var s = MfEngine.dayVote(day(), "p1", "p2")!!
        s = MfEngine.dayVote(s, "p1", "p3")!!
        assertEquals(mapOf("p1" to "p3"), s.dayVotes)
    }

    @Test fun dayResolvesOnlyAfterEveryoneVotes() {
        var s = day()
        for (v in listOf("p1", "p2", "p3", "p4")) {
            s = MfEngine.dayVote(s, v, "p5")!!
            assertNull(MfEngine.resolveDayVote(s))
        }
        s = MfEngine.dayVote(s, "p5", "p1")!!
        val r = MfEngine.resolveDayVote(s)!!
        assertEquals(MfPhase.DAY_RESULT, r.phase)
        assertEquals("p5", r.lastLynched)
        assertFalse(r.player("p5")!!.alive)
    }

    @Test fun tiedDayVoteLynchesNobody() {
        var s = day()
        s = MfEngine.dayVote(s, "p1", "p2")!!
        s = MfEngine.dayVote(s, "p2", "p1")!!
        s = MfEngine.dayVote(s, "p3", "p2")!!
        s = MfEngine.dayVote(s, "p4", "p1")!!
        s = MfEngine.dayVote(s, "p5", "p3")!!
        val r = MfEngine.resolveDayVote(s)!!
        assertEquals("", r.lastLynched)
        assertTrue(r.players.all { it.alive })
    }

    // ---------- برنده ----------
    @Test fun winnerRules() {
        assertEquals(MfWinner.NONE, MfEngine.computeWinner(night()))
        val noMafia = night().copy(players = night().players.map { if (it.name == "p1") it.copy(alive = false) else it })
        assertEquals(MfWinner.CITIZENS, MfEngine.computeWinner(noMafia))
        val parity = night().copy(players = night().players.map { if (it.name in setOf("p4", "p5")) it.copy(alive = false) else it })
        // مافیا ۱ در برابر دکتر+کارآگاه ۲ → هنوز ادامه دارد
        assertEquals(MfWinner.NONE, MfEngine.computeWinner(parity))
        val equal = parity.copy(players = parity.players.map { if (it.name == "p3") it.copy(alive = false) else it })
        assertEquals(MfWinner.MAFIA, MfEngine.computeWinner(equal))
    }
}

class MfViewForTest {
    private fun s(phase: MfPhase = MfPhase.NIGHT) = MfSnapshot(
        phase = phase,
        players = (1..5).map { MfPlayer("p$it", it - 1) },
        hostName = "p1",
        roles = mapOf(
            "p1" to MfRole.MAFIA, "p2" to MfRole.MAFIA, "p3" to MfRole.DOCTOR,
            "p4" to MfRole.DETECTIVE, "p5" to MfRole.CITIZEN,
        ),
        mafiaVotes = mapOf("p1" to "p5"),
        doctorSave = "p3",
        detectiveCheck = "p1",
    )

    @Test fun citizenSeesOnlyOwnRoleAndNoSecrets() {
        val v = MfEngine.viewFor(s(), "p5")
        assertEquals(mapOf("p5" to MfRole.CITIZEN), v.roles)
        assertTrue(v.mafiaVotes.isEmpty())
        assertEquals("", v.doctorSave)
        assertEquals("", v.detectiveCheck)
    }

    @Test fun mafiaSeesTeammatesAndTheirVotesButNotDoctorOrDetective() {
        val v = MfEngine.viewFor(s(), "p2")
        assertEquals(setOf("p1", "p2"), v.roles.keys)
        assertEquals(mapOf("p1" to "p5"), v.mafiaVotes)
        assertEquals("", v.doctorSave)
        assertEquals("", v.detectiveCheck)
    }

    @Test fun doctorSeesOwnChoiceOnly() {
        val v = MfEngine.viewFor(s(), "p3")
        assertEquals("p3", v.doctorSave)
        assertEquals(mapOf("p3" to MfRole.DOCTOR), v.roles)
        assertEquals("", v.detectiveCheck)
    }

    @Test fun detectiveLearnsOnlyTheCheckedPlayersRole() {
        val v = MfEngine.viewFor(s(), "p4")
        assertEquals("p1", v.detectiveCheck)
        assertEquals(setOf("p4", "p1"), v.roles.keys)
        assertEquals(MfRole.MAFIA, v.roleOf("p1"))
    }

    @Test fun killedAndLynchedRolesBecomePublic() {
        val v = MfEngine.viewFor(s(MfPhase.DAY_RESULT).copy(lastKilled = "p3", lastLynched = "p2"), "p5")
        assertEquals(setOf("p5", "p3", "p2"), v.roles.keys)
    }

    @Test fun gameOverRevealsEverything() {
        val full = s(MfPhase.GAME_OVER)
        assertEquals(full, MfEngine.viewFor(full, "p5"))
    }

    @Test fun unknownViewerSeesNoRoles() {
        val v = MfEngine.viewFor(s(), "stranger")
        assertTrue(v.roles.isEmpty())
    }
}
