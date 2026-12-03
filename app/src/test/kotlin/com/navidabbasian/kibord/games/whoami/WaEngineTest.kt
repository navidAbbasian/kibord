package com.navidabbasian.kibord.games.whoami

import com.navidabbasian.kibord.games.whoami.engine.WaEngine
import com.navidabbasian.kibord.games.whoami.model.WaPhase
import com.navidabbasian.kibord.games.whoami.model.WaPlayer
import com.navidabbasian.kibord.games.whoami.model.WaSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class WaEngineTest {
    private fun lobby(n: Int) = WaSnapshot(players = (1..n).map { WaPlayer("p$it", it - 1) }, hostName = "p1")

    private fun playing(n: Int = 3, questions: Int = 3) = lobby(n).copy(
        phase = WaPhase.PLAY,
        questionsTotal = questions,
        assignments = (1..n).associate { "p$it" to "اسم$it" },
    )

    @Test fun ringGivesEveryoneExactlyOneTargetAndOneWriter() {
        for (n in 2..8) {
            for (seed in 1..10) {
                val names = (1..n).map { "p$it" }
                val t = WaEngine.buildTargets(names, Random(seed))
                assertEquals("everyone writes", names.toSet(), t.keys)
                assertTrue(t.values.all { it.size == 1 })
                val targets = t.values.flatten()
                assertEquals("everyone is a target once", names.toSet(), targets.toSet())
                assertEquals(n, targets.size)
                assertTrue("nobody writes for themselves", t.all { (w, l) -> w !in l })
            }
        }
    }

    @Test fun ringNeedsAtLeastTwoPlayers() {
        assertTrue(WaEngine.buildTargets(emptyList()).isEmpty())
        assertTrue(WaEngine.buildTargets(listOf("a")).isEmpty())
    }

    @Test fun dealNeedsTwoConnectedAndResetsRoundState() {
        assertNull(WaEngine.deal(lobby(1), 1))
        val dirty = lobby(3).copy(
            guessedOrder = listOf("p1"), outPlayers = listOf("p2"), assignments = mapOf("p1" to "x"),
            players = lobby(3).players.map { it.copy(totalScore = 9) },
        )
        val r = WaEngine.deal(dirty, 2, resetScores = true, random = Random(1))!!
        assertEquals(WaPhase.WRITE, r.phase)
        assertEquals(2, r.roundIndex)
        assertTrue(r.guessedOrder.isEmpty() && r.outPlayers.isEmpty() && r.assignments.isEmpty())
        assertTrue(r.players.all { it.totalScore == 0 })
        assertEquals(3, r.targets.size)
        assertTrue(WaEngine.deal(dirty, 2, random = Random(1))!!.players.all { it.totalScore == 9 })
    }

    @Test fun disconnectedPlayersAreLeftOutOfTheRing() {
        val s = lobby(4).copy(players = lobby(4).players.map { if (it.name == "p4") it.copy(connected = false) else it })
        val r = WaEngine.deal(s, 1, random = Random(1))!!
        assertTrue("p4" !in r.targets.keys && r.targets.values.none { "p4" in it })
    }

    @Test fun writeAdvancesOnlyWhenEveryoneWrote() {
        var s = WaEngine.deal(lobby(3), 1, random = Random(2))!!
        assertEquals(WaPhase.WRITE, WaEngine.advanceWrite(s).phase)
        for ((writer, targets) in s.targets) {
            s = s.copy(assignments = s.assignments + (targets.single() to "اسمِ-$writer"))
        }
        assertEquals(WaPhase.COUNTDOWN, WaEngine.advanceWrite(s).phase)
    }

    @Test fun disconnectedWriterDoesNotBlockWrite() {
        var s = WaEngine.deal(lobby(3), 1, random = Random(2))!!
        val gone = "p3"
        // بقیه برای هدف‌های وصل نوشته‌اند؛ p3 رفته
        s = s.copy(players = s.players.map { if (it.name == gone) it.copy(connected = false) else it })
        for ((writer, targets) in s.targets) {
            val t = targets.single()
            if (writer != gone && t != gone) s = s.copy(assignments = s.assignments + (t to "x"))
        }
        if (s.assignments.isNotEmpty()) assertEquals(WaPhase.COUNTDOWN, WaEngine.advanceWrite(s).phase)
    }

    @Test fun questionUsedCountsDownAndBurnsAtZero() {
        var s = playing(questions = 2)
        s = WaEngine.questionUsed(s, "p1")!!
        assertEquals(1, s.questionsUsedOf("p1"))
        assertTrue(s.outPlayers.isEmpty())
        s = WaEngine.questionUsed(s, "p1")!!
        assertEquals(listOf("p1"), s.outPlayers)
        assertNull("out players cannot ask more", WaEngine.questionUsed(s, "p1"))
    }

    @Test fun questionUsedRejectedOutsidePlay() {
        assertNull(WaEngine.questionUsed(playing().copy(phase = WaPhase.WRITE), "p1"))
        assertNull(WaEngine.questionUsed(playing(), "ghost"))
    }

    @Test fun guessingScoresRemainingQuestionsWithMinimumOne() {
        var s = playing(questions = 5)
        s = WaEngine.questionUsed(WaEngine.questionUsed(s, "p1")!!, "p1")!! // ۳ سوال مانده
        s = WaEngine.markGuessed(s, "p1")!!
        assertEquals(3, s.player("p1")!!.totalScore)
        assertEquals(listOf("p1"), s.guessedOrder)
        // سوال‌ها تمام شده ولی هنوز بیرون نرفته‌اند → حداقل ۱ امتیاز
        val last = playing(questions = 1).copy(questionsUsed = mapOf("p2" to 1))
        assertEquals(1, WaEngine.markGuessed(last, "p2")!!.player("p2")!!.totalScore)
        assertNull("cannot guess twice", WaEngine.markGuessed(s, "p1"))
    }

    @Test fun roundEndsWhenNobodyConnectedIsStillPlaying() {
        var s = playing(n = 3, questions = 1)
        s = WaEngine.markGuessed(s, "p1")!!
        assertEquals(WaPhase.PLAY, WaEngine.advanceRound(s).phase)
        s = WaEngine.questionUsed(s, "p2")!! // p2 سوخت
        assertEquals(WaPhase.PLAY, WaEngine.advanceRound(s).phase)
        s = WaEngine.markGuessed(s, "p3")!!
        assertEquals(WaPhase.ROUND_RESULT, WaEngine.advanceRound(s).phase)
    }

    @Test fun disconnectingTheLastActivePlayerEndsRound() {
        var s = playing(n = 2, questions = 3)
        s = WaEngine.markGuessed(s, "p1")!!
        s = s.copy(players = s.players.map { if (it.name == "p2") it.copy(connected = false) else it })
        assertEquals(WaPhase.ROUND_RESULT, WaEngine.advanceRound(s).phase)
        assertNotNull(s)
    }
}
