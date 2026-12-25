package com.navidabbasian.kibord.games

import com.navidabbasian.kibord.core.content.dealWords
import com.navidabbasian.kibord.core.content.wordIdentity
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class WordCycleTest {
    @Test fun equivalentSpellingsShareOneCard() {
        val variants = listOf("سيب زميني", "سیب‌زمینی", "سیب زمینی", "سِیب‌زمینی")
        assertEquals(1, variants.map(::wordIdentity).distinct().size)
        val batch = dealWords(variants + "چای", setOf("سيب زميني"), 1)
        assertEquals(listOf("چای"), batch.cards)
    }

    @Test fun everyWordIsDealtBeforeRolloverEvenWithAnIncompleteLastBoard() {
        val words = List(73) { "کارت $it" }
        val rng = Random(23)
        val a = dealWords(words, emptySet(), 25, rng)
        val b = dealWords(words, a.remember.toSet(), 25, rng)
        val seen = (a.remember + b.remember).toSet()
        assertEquals(50, seen.size)
        val c = dealWords(words, seen, 25, rng)
        assertTrue(c.newCycle)
        assertEquals(25, c.cards.distinct().size)
        assertEquals(2, c.remember.size)
        assertEquals(words.toSet(), seen + c.cards)
        assertTrue(c.remember.all { it in seen })
    }

    @Test fun installationStartsAreNotBoundToFileOrder() {
        val pool = List(100) { "واژه $it" }
        val starts = List(20) { dealWords(pool, emptySet(), 25, Random(it)).cards.first() }
        assertTrue(starts.distinct().size > 10)
    }
}
