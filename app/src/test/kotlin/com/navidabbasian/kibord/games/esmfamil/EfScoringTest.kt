package com.navidabbasian.kibord.games.esmfamil

import com.navidabbasian.kibord.games.esmfamil.logic.EfScoring
import com.navidabbasian.kibord.games.esmfamil.model.EfAnswer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EfScoringTest {

    private fun ans(player: String, text: String, topic: String = "اسم", rejected: Boolean = false, judged: Int? = null) =
        EfAnswer(player = player, topic = topic, text = text, rejected = rejected, judgedScore = judged)

    private fun score(list: List<EfAnswer>, letter: String = "ب") =
        EfScoring.computeScores(list, letter).associate { it.player to it.score }

    @Test
    fun normalizeUnifiesArabicAndPersianLetters() {
        assertEquals(EfScoring.normalize("كبوتر"), EfScoring.normalize("کبوتر"))
        assertEquals(EfScoring.normalize("علي"), EfScoring.normalize("علی"))
        assertEquals(EfScoring.normalize("آب"), EfScoring.normalize("اب"))
    }

    @Test
    fun normalizeIgnoresSpacesAndZwnj() {
        assertEquals(EfScoring.normalize("بهار نارنج"), EfScoring.normalize("بهار‌نارنج"))
    }

    @Test
    fun startsWithLetterTreatsAlefVariantsAsSame() {
        assertTrue(EfScoring.startsWithLetter("آبان", "ا"))
        assertTrue(EfScoring.startsWithLetter("ابر", "آ"))
        assertFalse(EfScoring.startsWithLetter("بابک", "ا"))
        assertTrue(EfScoring.startsWithLetter("هر چیز", ""))
    }

    @Test
    fun uniqueAnswerAmongSeveralGetsTen() {
        val s = score(listOf(ans("a", "بابک"), ans("b", "بهرام"), ans("c", "بهرام")))
        assertEquals(10, s["a"])
        assertEquals(5, s["b"])
    }

    @Test
    fun sharedAnswersGetFive() {
        val result = EfScoring.computeScores(
            listOf(ans("a", "بهرام"), ans("b", "بهرام"), ans("c", "بابک")), "ب",
        )
        assertEquals(5, result.first { it.player == "a" }.score)
        assertEquals(5, result.first { it.player == "b" }.score)
        assertEquals(10, result.first { it.player == "c" }.score)
    }

    @Test
    fun soleAnswererGetsTwenty() {
        val s = score(listOf(ans("a", "بابک"), ans("b", ""), ans("c", "الف")))
        assertEquals(20, s["a"])
        assertEquals(0, s["b"])
        assertEquals(0, s["c"]) // حرف اشتباه
    }

    @Test
    fun singleCharAndRejectedAreZero() {
        val s = score(listOf(ans("a", "ب"), ans("b", "بابک", rejected = true), ans("c", "بهرام")))
        assertEquals(0, s["a"])
        assertEquals(0, s["b"])
        assertEquals(20, s["c"])
    }

    @Test
    fun hostJudgedScoreOverridesComputed() {
        val s = score(listOf(ans("a", "بابک", judged = 0), ans("b", "بهرام", judged = 20)))
        assertEquals(0, s["a"])
        assertEquals(20, s["b"])
    }

    @Test
    fun topicsAreScoredIndependently() {
        val r = EfScoring.computeScores(
            listOf(ans("a", "بابک", "اسم"), ans("b", "بابک", "فامیل"), ans("a", "بهرام", "فامیل")),
            "ب",
        )
        assertEquals(20, r.first { it.player == "a" && it.topic == "اسم" }.score)
        assertEquals(10, r.first { it.player == "b" && it.topic == "فامیل" }.score)
    }

    @Test
    fun roundTotalsSumPerPlayer() {
        val totals = EfScoring.roundTotals(
            listOf(ans("a", "x").copy(score = 10), ans("a", "y").copy(score = 5), ans("b", "z").copy(score = 20)),
        )
        assertEquals(15, totals["a"])
        assertEquals(20, totals["b"])
    }

    @Test
    fun rejectionNeedsStrictMajorityOfOthers() {
        assertFalse(EfScoring.isRejected(1, 4)) // ۱ از ۳ نفر
        assertTrue(EfScoring.isRejected(2, 4))
        assertFalse(EfScoring.isRejected(1, 3)) // ۱ از ۲ = نصف، اکثریت نیست
        assertTrue(EfScoring.isRejected(2, 3))
    }
}
