package com.navidabbasian.kibord.games.nofoozi

import com.navidabbasian.kibord.games.nofoozi.engine.NfEngine
import com.navidabbasian.kibord.games.nofoozi.model.NF_CITIZEN_SCORE
import com.navidabbasian.kibord.games.nofoozi.model.NF_MAX_PLAYERS
import com.navidabbasian.kibord.games.nofoozi.model.NF_UNDERCOVER_SCORE
import com.navidabbasian.kibord.games.nofoozi.model.NfPair
import com.navidabbasian.kibord.games.nofoozi.model.NfPhase
import com.navidabbasian.kibord.games.nofoozi.model.NfPlayer
import com.navidabbasian.kibord.games.nofoozi.model.NfSnapshot
import com.navidabbasian.kibord.games.nofoozi.model.undercoverCountFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class NfEngineTest {
    private val pair = NfPair("چای", "قهوه")

    private fun lobby(n: Int) = NfSnapshot(
        players = (1..n).map { NfPlayer("p$it", it - 1) },
        hostName = "p1",
    )

    private fun dealt(n: Int = 4, seed: Int = 1) = NfEngine.deal(lobby(n), pair, 1, resetScores = true, random = Random(seed))!!

    /** وضعیتِ رای‌گیری با نفوذیِ مشخص */
    private fun voting(under: List<String> = listOf("p1"), n: Int = 4) = lobby(n).copy(
        phase = NfPhase.VOTE,
        roundIndex = 1,
        undercoverNames = under,
        words = (1..n).associate { "p$it" to if ("p$it" in under) "قهوه" else "چای" },
    )

    // ---------- ورود ----------
    @Test fun joinRules() {
        assertEquals("اسم خالی است", NfEngine.acceptJoin(lobby(2), "").error)
        assertNotNull(NfEngine.acceptJoin(lobby(2), "p1").error)
        assertNotNull(NfEngine.acceptJoin(lobby(2).copy(phase = NfPhase.VOTE), "x").error)
        assertEquals("ظرفیت بازی پر است", NfEngine.acceptJoin(lobby(NF_MAX_PLAYERS), "x").error)
        val ok = NfEngine.acceptJoin(lobby(2), "x")
        assertNull(ok.error)
        assertEquals(2, ok.snapshot.players.last().colorIndex)
    }

    @Test fun disconnectedCanRejoinMidGame() {
        val s = NfEngine.markDisconnected(voting(), "p3")
        val r = NfEngine.acceptJoin(s, "p3")
        assertNull(r.error)
        assertTrue(r.snapshot.player("p3")!!.connected)
    }

    @Test fun roundsAreClamped() {
        assertEquals(1, NfEngine.setRounds(lobby(3), 0).totalRounds)
        assertEquals(10, NfEngine.setRounds(lobby(3), 99).totalRounds)
    }

    // ---------- قرعه ----------
    @Test fun dealNeedsEnoughConnectedPlayers() {
        assertNull(NfEngine.deal(lobby(2), pair, 1))
        assertNull(NfEngine.deal(NfEngine.markDisconnected(lobby(3), "p3"), pair, 1))
    }

    @Test fun dealAssignsOneUndercoverWithTheSimilarWord() {
        for (seed in 1..20) {
            val s = dealt(5, seed)
            assertEquals(NfPhase.REVEAL, s.phase)
            assertEquals(1, s.undercoverNames.size)
            val under = s.undercoverNames.single()
            val citizenWords = s.words.filterKeys { it != under }.values.toSet()
            assertEquals(1, citizenWords.size)
            assertEquals(setOf(pair.word, pair.similar), citizenWords + s.words.getValue(under))
            assertTrue(s.words.getValue(under) !in citizenWords)
        }
    }

    @Test fun nineOrMorePlayersGetTwoUndercovers() {
        assertEquals(1, undercoverCountFor(8))
        assertEquals(2, NfEngine.deal(lobby(9), pair, 1, random = Random(3))!!.undercoverNames.size)
    }

    @Test fun undercoverIsNeverADisconnectedPlayer() {
        val base = NfEngine.markDisconnected(lobby(5), "p5")
        for (seed in 1..30) {
            assertFalse("p5" in NfEngine.deal(base, pair, 1, random = Random(seed))!!.undercoverNames)
        }
    }

    @Test fun resetScoresOnlyWhenAsked() {
        val scored = lobby(4).copy(players = lobby(4).players.map { it.copy(totalScore = 7) })
        assertTrue(NfEngine.deal(scored, pair, 1, resetScores = true)!!.players.all { it.totalScore == 0 })
        assertTrue(NfEngine.deal(scored, pair, 2)!!.players.all { it.totalScore == 7 })
    }

    // ---------- پخش و بحث ----------
    @Test fun revealAdvancesWhenEveryoneSeen() {
        var s = dealt(3)
        for (p in listOf("p1", "p2")) s = NfEngine.advanceReveal(NfEngine.markSeen(s, p)!!)
        assertEquals(NfPhase.REVEAL, s.phase)
        s = NfEngine.advanceReveal(NfEngine.markSeen(s, "p3")!!)
        assertEquals(NfPhase.DISCUSSION, s.phase)
    }

    @Test fun disconnectedPlayerDoesNotBlockReveal() {
        var s = dealt(3)
        s = NfEngine.markSeen(NfEngine.markSeen(s, "p1")!!, "p2")!!
        assertEquals(NfPhase.DISCUSSION, NfEngine.advanceReveal(NfEngine.markDisconnected(s, "p3")).phase)
    }

    @Test fun markSeenRejectsWrongPhaseAndStrangers() {
        assertNull(NfEngine.markSeen(voting(), "p1"))
        assertNull(NfEngine.markSeen(dealt(), "stranger"))
    }

    @Test fun startVoteOnlyFromDiscussion() {
        assertNull(NfEngine.startVote(dealt()))
        val d = dealt().copy(phase = NfPhase.DISCUSSION)
        assertEquals(NfPhase.VOTE, NfEngine.startVote(d)!!.phase)
    }

    // ---------- رای ----------
    @Test fun voteValidation() {
        val s = voting()
        assertNull(NfEngine.vote(s, "p1", "p1"))
        assertNull(NfEngine.vote(s, "p1", "ghost"))
        assertNull(NfEngine.vote(s, "ghost", "p1"))
        assertNull(NfEngine.vote(dealt(), "p1", "p2"))
    }

    @Test fun revotingReplaces() {
        var s = NfEngine.vote(voting(), "p1", "p2")!!
        s = NfEngine.vote(s, "p1", "p3")!!
        assertEquals(mapOf("p1" to "p3"), s.votes)
    }

    @Test fun voteWaitsForEveryConnectedPlayer() {
        var s = voting()
        for (v in listOf("p1", "p2", "p3")) {
            s = NfEngine.vote(s, v, "p4")!!
            assertNull(NfEngine.resolveVote(s))
        }
        s = NfEngine.vote(s, "p4", "p1")!!
        assertNotNull(NfEngine.resolveVote(s))
    }

    @Test fun catchingUndercoverScoresCitizens() {
        var s = voting(under = listOf("p1"))
        for (v in listOf("p2", "p3", "p4")) s = NfEngine.vote(s, v, "p1")!!
        s = NfEngine.vote(s, "p1", "p2")!!
        val r = NfEngine.resolveVote(s)!!
        assertEquals(NfPhase.ROUND_RESULT, r.phase)
        assertTrue(r.caught)
        assertEquals("p1", r.accusedName)
        assertEquals(0, r.player("p1")!!.totalScore)
        assertTrue(listOf("p2", "p3", "p4").all { r.player(it)!!.totalScore == NF_CITIZEN_SCORE })
    }

    @Test fun wrongAccusationScoresUndercover() {
        var s = voting(under = listOf("p1"))
        for (v in listOf("p1", "p3", "p4")) s = NfEngine.vote(s, v, "p2")!!
        s = NfEngine.vote(s, "p2", "p3")!!
        val r = NfEngine.resolveVote(s)!!
        assertFalse(r.caught)
        assertEquals("p2", r.accusedName)
        assertEquals(NF_UNDERCOVER_SCORE, r.player("p1")!!.totalScore)
        assertEquals(0, r.player("p3")!!.totalScore)
    }

    @Test fun tieMeansNobodyAccusedAndUndercoverEscapes() {
        var s = voting(under = listOf("p1"))
        s = NfEngine.vote(s, "p1", "p2")!!
        s = NfEngine.vote(s, "p2", "p1")!!
        s = NfEngine.vote(s, "p3", "p2")!!
        s = NfEngine.vote(s, "p4", "p1")!!
        val r = NfEngine.resolveVote(s)!!
        assertEquals("", r.accusedName)
        assertFalse(r.caught)
        assertEquals(NF_UNDERCOVER_SCORE, r.player("p1")!!.totalScore)
    }

    // ---------- راند بعد و پایان ----------
    @Test fun nextRoundDealsAgainThenEnds() {
        val mid = voting().copy(phase = NfPhase.ROUND_RESULT, totalRounds = 2, roundIndex = 1)
        val next = NfEngine.nextRound(mid, { pair }, Random(1))!!
        assertEquals(NfPhase.REVEAL, next.phase)
        assertEquals(2, next.roundIndex)
        val last = mid.copy(roundIndex = 2)
        assertEquals(NfPhase.GAME_OVER, NfEngine.nextRound(last, { error("no pair needed") })!!.phase)
        assertNull(NfEngine.nextRound(mid.copy(phase = NfPhase.VOTE), { pair }))
        assertNull(NfEngine.nextRound(mid, { null }))
    }

    @Test fun playAgainResetsEverythingButPlayers() {
        val r = NfEngine.playAgain(voting().copy(players = voting().players.map { it.copy(totalScore = 9) }))
        assertEquals(NfPhase.LOBBY, r.phase)
        assertTrue(r.words.isEmpty() && r.undercoverNames.isEmpty() && r.votes.isEmpty())
        assertTrue(r.players.all { it.totalScore == 0 })
        assertEquals(4, r.players.size)
    }

    @Test fun winnersAreTopScorersIncludingTies() {
        val s = lobby(3).copy(players = listOf(NfPlayer("a", 0, totalScore = 20), NfPlayer("b", 1, totalScore = 20), NfPlayer("c", 2, totalScore = 5)))
        assertEquals(listOf("a", "b"), NfEngine.winners(s).map { it.name })
        assertTrue(NfEngine.winners(lobby(0)).isEmpty())
    }

    // ---------- سانسور ----------
    @Test fun midRoundViewHidesOthersWordsAndUndercovers() {
        for (phase in listOf(NfPhase.REVEAL, NfPhase.DISCUSSION, NfPhase.VOTE)) {
            val v = NfEngine.viewFor(voting().copy(phase = phase), "p3")
            assertEquals(mapOf("p3" to "چای"), v.words)
            assertTrue(v.undercoverNames.isEmpty())
            assertEquals("چای", v.wordOf("p3"))
            assertFalse(v.isUndercover("p1"))
        }
    }

    @Test fun undercoverStillSeesOnlyOwnWord() {
        val v = NfEngine.viewFor(voting(), "p1")
        assertEquals(mapOf("p1" to "قهوه"), v.words)
    }

    @Test fun resultAndGameOverRevealEverything() {
        for (phase in listOf(NfPhase.ROUND_RESULT, NfPhase.GAME_OVER)) {
            val full = voting().copy(phase = phase)
            assertEquals(full, NfEngine.viewFor(full, "p3"))
        }
    }
}
