package com.navidabbasian.kibord.games.proverb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ProverbSplitTest {
    private fun card(text: String) = ProverbCard(text = text)

    @Test fun startAndEndRebuildTheFullProverb() {
        val text = "هر که بامش بیش برفش بیشتر"
        for (seed in 1..30) {
            val s = splitProverb(card(text), Random(seed))
            assertEquals(text, "${s.start} ${s.end}")
            assertEquals(text, s.full)
        }
    }

    @Test fun alwaysLeavesAtLeastOneWordOnEachSide() {
        for (words in 2..12) {
            val text = (1..words).joinToString(" ") { "کلمه$it" }
            for (seed in 1..20) {
                val s = splitProverb(card(text), Random(seed))
                assertTrue(s.start.isNotBlank() && s.end.isNotBlank())
                val shown = s.start.split(" ").size
                assertTrue("shown=$shown of $words", shown in 1 until words)
            }
        }
    }

    @Test fun shownShareStaysBetweenAThirdAndHalfForLongProverbs() {
        val text = (1..20).joinToString(" ") { "w$it" }
        for (seed in 1..30) {
            val shown = splitProverb(card(text), Random(seed)).start.split(" ").size
            assertTrue("shown=$shown", shown in 7..9)
        }
    }

    @Test fun extraWhitespaceIsNormalised() {
        val s = splitProverb(card("  یک   دو   سه   چهار "), Random(1))
        assertEquals("یک دو سه چهار", "${s.start} ${s.end}")
    }

    @Test(expected = IllegalArgumentException::class)
    fun singleWordCannotBeSplit() {
        splitProverb(card("تنها"))
    }
}
