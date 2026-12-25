package com.navidabbasian.kibord.games

import com.navidabbasian.kibord.core.content.wordIdentity
import com.navidabbasian.kibord.games.dor.model.DorCategory
import com.navidabbasian.kibord.games.esmfamilsorati.model.EfsTopic
import com.navidabbasian.kibord.games.forehead.FhCategory
import com.navidabbasian.kibord.games.gandegoo.model.GgCategory
import com.navidabbasian.kibord.games.nofoozi.model.NfPair
import com.navidabbasian.kibord.games.pantomime.model.PCategory
import com.navidabbasian.kibord.games.proverb.ProverbCard
import com.navidabbasian.kibord.games.spy.SpyLocation
import com.navidabbasian.kibord.games.taboo.model.TabooCard
import kotlinx.serialization.json.Json
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class ContentAssetsTest {
    private val json = Json { ignoreUnknownKeys = true }
    private inline fun <reified T> read(name: String): List<T> =
        json.decodeFromString<List<T>>(File("src/main/assets/$name.json").readText())

    private fun verify(values: List<String>, initialCount: Int) {
        val unique = values.mapTo(hashSetOf(), ::wordIdentity)
        assertFalse("" in unique)
        assertTrue("Found ${unique.size}, expected at least ${initialCount * 5}", unique.size >= initialCount * 5)
    }

    @Test fun wordListsHaveEnoughDistinctEntries() {
        verify(read<DorCategory>("words").flatMap { it.words }.map { it.text }, 1487)
        verify(read<FhCategory>("forehead").flatMap { it.words }.map { it.text }, 419)
        verify(read<SpyLocation>("spy").map { it.name }, 71)
        verify(read<Map<String,String>>("esmramz").map { it.getValue("word") }, 449)
        val topics = read<EfsTopic>("esmfamilsorati")
        assertEquals(topics.size, topics.distinctBy { it.id }.size)
        verify(topics.map { it.name }, 99)
    }

    @Test fun pairedWordsAndForbiddenCluesArePlayable() {
        val pairs = read<NfPair>("nofoozi")
        verify(pairs.map { it.word }, 83)
        val keys = pairs.map { setOf(wordIdentity(it.word), wordIdentity(it.similar)) }
        assertTrue(keys.all { it.size == 2 && "" !in it })
        assertEquals(keys.size, keys.distinct().size)
        val taboo = read<TabooCard>("taboo")
        verify(taboo.map { it.word }, 217)
        taboo.forEach { card ->
            assertEquals(5, card.forbidden.size)
            assertEquals(6, (card.forbidden + card.word).map(::wordIdentity).distinct().size)
        }
    }

    @Test fun allTiersAndSplitCardsAreUsable() {
        val proverbs = read<ProverbCard>("proverbs")
        verify(proverbs.map { it.text }, 803)
        assertTrue(proverbs.all { it.text.trim().split(Regex("\\s+")).size >= 3 })
        val categories = read<GgCategory>("gandegoo")
        verify(categories.flatMap { it.questions }.map { it.text }, 3329)
        categories.forEach { cat -> assertEquals(setOf(20,40,60),cat.questions.map { it.points }.toSet()) }
        for ((name,count) in listOf("pantomime" to 405, "sedasazi" to 180)) {
            val deck = read<PCategory>(name)
            assertTrue(deck.single { it.id == "golden" }.goldenWords.isNotEmpty())
            verify(deck.flatMap {
                if (it.id == "golden") it.goldenWords else {
                    assertTrue(it.words2.isNotEmpty() && it.words4.isNotEmpty() && it.words6.isNotEmpty())
                    it.words2 + it.words4 + it.words6
                }
            },count)
        }
    }
}
