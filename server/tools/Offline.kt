@file:OptIn(ExperimentalJsExport::class)
package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.*
import kotlinx.serialization.json.Json
import com.navidabbasian.kibord.games.hokm.engine.HokmRules
import com.navidabbasian.kibord.games.hokm.engine.HokmVariant

private val codec = Json { encodeDefaults = true }

// A browser tab hosts one local match. Seed it before replaying its moves.
@JsExport
fun configureLocal(seed: Int, level: String, colors: String) {
    localColors = colors.map { com.navidabbasian.kibord.games.ludo.engine.LudoColor.entries[it.digitToInt()] }
    shuffle = kotlin.random.Random(seed)
    difficulty = com.navidabbasian.kibord.games.dooz.engine.DoozDifficulty.valueOf(level)
}

@JsExport
class LocalMatch(kind:String, variant:String, goal:Int, people:String) {
    private val names = people.split('|')
    private val game = round(GameKind.valueOf(kind), names, GameVariant.valueOf(variant), goal)
    private var delay = game.breakMillis
    val turn get() = game.turn
    val pause get() = delay
    val pending get() = (game as? PenaltyRound)?.pendingPlacement == true
    val voting get() = (game as? PenaltyRound)?.voting == true
    fun view(seat:Int,ms:Int):String {
        val scene = if(ms>0) game.pausedScene(seat,ms) else game.view(seat)
        return codec.encodeToString(Scene.serializer(),scene)
    }
    fun winners():String? = game.winners?.joinToString(",")
    fun act(seat:Int,key:String,input:String,robots:Boolean){
        when {
            key=="@settle" -> (game as PenaltyRound).settle()
            key=="@bot" -> game.stepBot(true)
            key=="@expire" -> (game as PenaltyRound).expire()
            game is PenaltyRound && (key.startsWith("fine:")||key.startsWith("yes:")||key.startsWith("no:")) ->
                game.social(seat,key,if(robots) (1 until names.size).toSet() else emptySet())
            else -> game.act(seat,key,input)
        }
        delay=game.breakMillis
    }
}


// Replay only the initial public draw with an independent RNG. Never advance the match RNG.
@JsExport
fun openingAces(seed: Int, count: Int): String {
    require(count == 2 || count == 4)
    val variant = HokmVariant.entries.single { it.playerCount == count }
    return HokmRules.firstHakemDeal(variant, kotlin.random.Random(seed)).cards.joinToString("|") {
        "${it.seat}:${it.card.suit.name}:${it.card.rank.name}"
    }
}
