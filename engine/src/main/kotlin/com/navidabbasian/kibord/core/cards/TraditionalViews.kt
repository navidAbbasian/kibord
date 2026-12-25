package com.navidabbasian.kibord.core.cards

import kotlinx.serialization.Serializable

@Serializable
data class SevenGift(val id:Int,val from:Int,val to:Int,val card:Card?)

@Serializable
data class SevenFace(val turn:Int, val seats:Int, val top:Card, val suit:Suit,
    val step:Int, val debt:Int, val hand:List<Card>, val legal:List<Card>, val gift:SevenGift?=null) {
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
    if(seat==turn) hands[seat].filter(::legal) else emptyList(),
    transfer?.let { if(seat==it.from || seat==it.to) it else it.copy(card=null) })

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
data class FineMotion(val id:Int,val actor:Int,val card:Card?,val to:Int?,val ms:Int,val payers:List<Int>)

@Serializable
data class FineBallot(val id:Int,val target:Int,val requester:Int,val voters:List<Int>,
                      val yes:List<Int> = emptyList(),val no:List<Int> = emptyList()) {
    val required get()=voters.size/2+1
}

@Serializable
data class PenaltyFace(val turn:Int, val drawn:Card?, val center:List<Int>, val shown:List<Card?>, val penalties:List<Int>,
    val number:Int=0,val placed:Boolean=false,val challenged:List<Int> = emptyList(),
    val ballot:FineBallot?=null,val motion:FineMotion?=null,val tops:List<Card?> = emptyList(),val manual:Boolean=false,val previous:Int=-1) {
    fun keys()=when {
        ballot!=null -> emptyList()
        placed -> emptyList()
        drawn==null -> listOf("draw")
        else -> (-center.size until shown.size).map { it.toString() }
    }
    fun actor(id:Int)=if(id==number) turn else previous.takeIf { it>=0 } ?: id.mod(shown.size)
    fun targets(seat:Int) = listOf(number,number-1).filter {
        manual && ballot==null && it>=0 && it !in challenged && actor(it)!=seat
    }
}
fun PenaltyTable.face() = PenaltyFace(turn,drawn,center.toList(),shown.map { it.lastOrNull() },penalties.toList(),
    number,placed,challenged,ballot,motion,tops.toList(),true,previous)
fun PenaltyTable.perform(key:String) {
    require(key in face().keys())
    when(key) {
        "draw" -> draw()
        else -> place(key.toInt())
    }
}
fun PenaltyTable.social(seat:Int,key:String,bots:Set<Int> = emptySet()) {
    val id=key.substringAfter(':').toInt()
    when(key.substringBefore(':')) {
        "fine" -> requestFine(seat,id,bots)
        "yes","no" -> vote(seat,id,key.startsWith("yes:"))
        else -> throw IllegalArgumentException()
    }
}
