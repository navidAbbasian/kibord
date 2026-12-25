package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.core.cards.*
import com.navidabbasian.kibord.protocol.Choice
import com.navidabbasian.kibord.protocol.Scene

internal class SevenRound(seats:Int):Round() {
    private val game=WickedSeven(seats,shuffle)
    override val turn get()=game.turn
    override val winners get()=game.winner?.let { if(it<0) emptyList() else listOf(it) }
    override fun view(seat:Int):Scene {
        val face=game.face(seat)
        return Scene(game.event,options(seat){face.keys().map { Choice(it,it) }},seven=face)
    }
    override fun apply(key:String,input:String)=game.perform(key)
}

internal class PenaltyRound(seats:Int,decks:Int,fine:Int):Round() {
    private val game=PenaltyTable(seats,if(decks==0) (seats+3)/4 else decks,fine,shuffle)
    override val turn get()=game.turn
    override val winners get()=game.winner?.let(::listOf)
    override fun view(seat:Int):Scene {
        val face=game.face()
        return Scene(game.event,options(seat){face.keys().map { Choice(it,it) }},fineTable=face)
    }
    override val breakMillis get()=game.pauseMs
    val reviewable get()=game.placed && game.motion?.to!=null
    val voting get()=game.ballot!=null
    fun social(seat:Int,key:String,bots:Set<Int>)=game.social(seat,key,bots)
    fun expire()=game.reject()
    override fun continuesTurn(key:String)=key!="done"
    override fun bot()=(if(game.placed) "done" else if(game.drawn==null) "draw" else game.destinations().first().toString()) to ""
    override fun apply(key:String,input:String)=game.perform(key)
}
