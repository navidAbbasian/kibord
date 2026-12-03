package com.navidabbasian.kibord.games.esmfamil

import com.navidabbasian.kibord.games.esmfamil.logic.EfBot
import com.navidabbasian.kibord.games.esmfamil.logic.EfBotLevel
import com.navidabbasian.kibord.games.esmfamil.logic.EfScoring
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class EfBotTest {
    @Test fun answersStartWithRoundLetter() {
        repeat(50) { seed ->
            val a = EfBot.answersFor(listOf("اسم"), "ب", EfBotLevel.HARD, Random(seed))
            val w = a.getValue("اسم")
            if (w.isNotEmpty()) assertTrue(w, EfScoring.startsWithLetter(w, "ب"))
        }
    }

    @Test fun unknownTopicStaysEmpty() {
        val a = EfBot.answersFor(listOf("موضوع ناشناخته‌ی من"), "ب", EfBotLevel.HARD, Random(1))
        assertEquals("", a.getValue("موضوع ناشناخته‌ی من"))
    }

    @Test fun hardKnowsMoreThanEasy() {
        fun known(level: EfBotLevel) = (0 until 400).count {
            EfBot.answersFor(listOf("اسم"), "ب", level, Random(it)).getValue("اسم").isNotEmpty()
        }
        assertTrue(known(EfBotLevel.HARD) > known(EfBotLevel.EASY))
    }

    @Test fun knowsAllRequiresNonEmptyAndNoBlanks() {
        assertFalse(EfBot.knowsAll(emptyMap()))
        assertFalse(EfBot.knowsAll(mapOf("اسم" to "بابک", "فامیل" to "")))
        assertTrue(EfBot.knowsAll(mapOf("اسم" to "بابک", "فامیل" to "باقری")))
    }
}
