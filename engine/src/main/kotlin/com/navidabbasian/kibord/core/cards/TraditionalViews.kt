package com.navidabbasian.kibord.core.cards

import kotlinx.serialization.Serializable

@Serializable
data class SevenFace(val turn:Int, val seats:Int, val top:Card, val suit:Suit,
    val step:Int, val debt:Int, val hand:List<Card>, val legal:List<Card>) {
    fun keys() = buildList {
        if(legal.isEmpty()) add("draw")
        for(c in legal) when {
            c.rank==Rank.JACK -> Suit.entries.forEach { add("${c.id}:${it.name}") }
            c.rank==Rank.TWO && hand.size>1 -> for(i in 0 until seats) if(i!=turn)
                for(gift in hand) if(gift!=c) add("${c.id}:$i:${gift.id}")
            else -> add(c.id)
        }
    }
}

fun WickedSeven.face(seat:Int) = SevenFace(turn,seats,top,suit,step,debt,hands[seat].toList(),
    if(seat==turn) hands[seat].filter(::legal) else emptyList())

fun WickedSeven.perform(key:String) {
    require(key in face(turn).keys())
    if(key=="draw") return draw()
    val parts=key.split(':')
    val c=Card.parse(parts[0])!!
    when(parts.size) {
        2 -> play(c,color=Suit.valueOf(parts[1]))
        3 -> play(c,target=parts[1].toInt(),gift=Card.parse(parts[2]))
        else -> play(c)
    }
}

@Serializable
data class PenaltyFace(val turn:Int, val drawn:Card?, val center:List<Int>, val shown:List<Card?>, val penalties:List<Int>) {
    fun keys()=if(drawn==null) listOf("draw") else (-center.size until shown.size).map { it.toString() }
}
fun PenaltyTable.face() = PenaltyFace(turn,drawn,center.toList(),shown.map { it.lastOrNull() },penalties.toList())
fun PenaltyTable.perform(key:String) {
    require(key in face().keys())
    if(key=="draw") draw() else place(key.toInt())
}
