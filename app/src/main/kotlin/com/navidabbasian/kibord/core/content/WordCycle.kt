package com.navidabbasian.kibord.core.content

import kotlin.random.Random

/** Spaces, half-spaces and Arabic keyboard variants do not make a new card. */
internal fun wordIdentity(text: String): String = buildString {
    for (c in text) when (c) {
        'ي', 'ى' -> append('ی')
        'ك' -> append('ک')
        in 'ً'..'ْ', 'ـ' -> Unit
        else -> if (c.isLetterOrDigit()) append(c.lowercaseChar())
    }
}

internal data class WordBatch(val cards: List<String>, val newCycle: Boolean, val remember: List<String>)

/** Use the tail of the current cycle before drawing from a newly shuffled deck. */
internal fun dealWords(pool: List<String>, seen: Set<String>, count: Int, random: Random = Random.Default): WordBatch {
    val unique = pool.distinctBy(::wordIdentity)
    require(count in 1..unique.size)
    val used = seen.mapTo(hashSetOf(), ::wordIdentity)
    val (old, fresh) = unique.partition { wordIdentity(it) in used }
    if (fresh.size >= count) {
        val cards = fresh.shuffled(random).take(count)
        return WordBatch(cards, false, cards)
    }
    val extra = old.shuffled(random).take(count - fresh.size)
    return WordBatch((fresh + extra).shuffled(random), true, extra)
}
