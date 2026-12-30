package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.*
import kotlinx.serialization.Serializable
import java.security.SecureRandom
import kotlin.random.Random

/** Scope entropy to one synchronous rule transition. No seed is shared with clients. */
@Serializable
internal data class Draws(val bits:MutableList<Int> = mutableListOf(),val nonces:MutableList<String> = mutableListOf()) {
    private class Cursor(val data:Draws,val replay:Boolean) { var bit=0; var nonce=0 }
    companion object {
        private val source=SecureRandom()
        private val current=ThreadLocal<Cursor>()
        val random=object:Random() {
            override fun nextBits(bitCount:Int):Int {
                val c=current.get()
                if(c!=null && c.replay)return c.data.bits[c.bit++]
                val value=if(bitCount==0)0 else source.nextInt().ushr(32-bitCount)
                c?.data?.bits?.add(value)
                return value
            }
        }
        fun nonce():String {
            val c=current.get()
            if(c!=null && c.replay)return c.data.nonces[c.nonce++]
            return FairRoll.nonce().also { c?.data?.nonces?.add(it) }
        }
    }
    fun <T> run(replay:Boolean=false,action:()->T):T {
        check(current.get()==null)
        val cursor=Cursor(this,replay)
        current.set(cursor)
        try {
            val result=action()
            if(replay)check(bits.size==cursor.bit && nonces.size==cursor.nonce)
            return result
        } finally {current.remove()}
    }
}

@Serializable
internal data class RoundEvent(
    val op:String,val seat:Int=0,val key:String="",val input:String="",val bots:Set<Int> = emptySet(),
    val draws:Draws=Draws()
) {
    fun applyTo(round:Round,replay:Boolean):String=draws.run(replay) {
        when(op) {
            "move" -> round.act(seat,key,input)
            "social" -> (round as PenaltyRound).social(seat,key,bots)
            "expire" -> (round as PenaltyRound).expire()
            "settle" -> (round as PenaltyRound).settle()
            "bot","practice" -> return@run round.stepBot(op=="practice")
            else -> error("Unsupported round event")
        }
        key
    }
}

@Serializable
internal class RoundHistory(
    val initial:Draws=Draws(),val events:MutableList<RoundEvent> = mutableListOf()
) {
    fun create(game:GameKind,names:List<String>,variant:GameVariant,goal:Int,replay:Boolean):Round {
        val result=initial.run(replay){round(game,names,variant,goal)}
        if(replay)events.forEach { it.applyTo(result,true) }
        return result
    }
    fun apply(round:Round,event:RoundEvent):String {
        val key=event.applyTo(round,false)
        events.add(event)
        return key
    }
}

@Serializable
internal data class TableRecord(
    val game:GameKind,val members:List<String?>,val players:List<Person>,val ranked:Boolean,
    val variant:GameVariant,val goal:Int,val fixed:Boolean,val period:Int,
    val history:RoundHistory,val turn:Int,val seq:Int,val misses:IntArray,val grace:LongArray,
    val replaced:Set<Int>,val covered:Boolean,val auto:Int?,val lastAuto:Int?,
    val start:Long,val deadline:Long,val bot:Long,val vote:Long,
    val chat:List<Pair<String,String>>,val schema:Int=1,
    val friendsOnly:Boolean=false,val hold:Long=0,val votes:Set<Int> = emptySet(),
    val proposal:String="",val expires:Long=0,val pauseUsed:Boolean=false,val cupId:String?=null,val turnSeconds:Int=30,val appearanceSeat:Int?=null,val bgMillis:List<Long> = emptyList()
)
@Serializable
internal data class WaitingRecord(
    val id:String,val game:GameKind,val size:Int,val ranked:Boolean,val elapsed:Long,val room:String,
    val host:Boolean,val variant:GameVariant,val goal:Int,val token:String,val partner:String?,val listed:Boolean,val turnSeconds:Int=30
)
