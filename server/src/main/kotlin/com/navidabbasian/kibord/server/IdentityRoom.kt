package com.navidabbasian.kibord.server

import kotlinx.serialization.Serializable
import java.util.UUID
import java.security.SecureRandom

@Serializable
internal data class IdentityAction(val op:String,val code:String="",val word:String="",val limit:Int=10,val round:Int=0,val remaining:Int=0)
@Serializable
internal data class IdentityView(val code:String,val host:Boolean,val phase:String,val names:List<String>,val scores:List<Int>,
    val round:Int,val remaining:Int,val target:String="",val others:List<String> = emptyList(),val answered:Boolean=false)

internal class IdentityRooms(private val now:()->Long=System::currentTimeMillis) {
    private val random=SecureRandom()
    private class Room(val code:String,val limit:Int,var touched:Long){
        val players=linkedMapOf<UUID,String>()
        val scores=mutableMapOf<UUID,Int>()
        val words=mutableMapOf<UUID,String>()
        val asked=mutableMapOf<UUID,Int>()
        val done=mutableSetOf<UUID>()
        var rotation=0
        var round=0
        val phase get()=when {
            round==0 -> "waiting"
            words.size<players.size -> "write"
            done.size<players.size -> "ask"
            else -> "scores"
        }
    }
    private val rooms=mutableMapOf<String,Room>()
    @Synchronized fun clean(){rooms.values.removeIf { now()-it.touched>3600000 }}
    @Synchronized fun act(user:User,a:IdentityAction):IdentityView{
        clean()
        val id=user.id
        val room=if(a.op=="create"){
            require(a.limit in listOf(10,20) && rooms.size<500)
            rooms.values.removeIf { it.players.keys.firstOrNull()==id }
            val alphabet="ABCDEFGHJKLMNPQRSTUVWXYZ"
            val key=generateSequence { buildString { repeat(6){append(alphabet[random.nextInt(alphabet.length)])} } }.first { it !in rooms }
            Room(key,a.limit,now()).also { rooms[key]=it }
        }else requireNotNull(rooms[a.code])
        with(room){
            if(a.op in listOf("create","join") && id !in players){
                require(players.size<8 && round==0)
                players[id]=user.displayName
                scores[id]=0
            }
            require(id in players)
            val host=players.keys.first()==id
            val order=players.keys.toList()
            val target=order[(order.indexOf(id)+rotation)%order.size]
            val count=asked[id] ?: 0
            when(a.op){
                "start" -> {
                    require(host && players.size>=2 && a.round==round && phase in listOf("waiting","scores"))
                    round++
                    rotation=1+random.nextInt(players.size-1)
                    words.clear();asked.clear();done.clear()
                }
                "word" -> {
                    require(phase=="write" && a.round==round && target !in words && a.word.trim().length in 1..30)
                    words[target]=a.word.trim()
                }
                "ask","solved","pass" -> {
                    require(phase=="ask" && a.round==round && id !in done && a.remaining==limit-count)
                    if(a.op=="solved")scores[id]=scores.getValue(id)+limit-count
                    if(a.op=="ask")asked[id]=count+1
                    if(a.op!="ask" || count+1==limit)done.add(id)
                }
                "join","create","view" -> Unit
                else -> throw IllegalArgumentException()
            }
            if(a.op!="view")touched=now()
            val next=order[(order.indexOf(id)+rotation)%order.size]
            return IdentityView(code,host,phase,players.values.toList(),order.map { scores.getValue(it) },round,limit-(asked[id] ?: 0),
                if(phase=="write" && next !in words)players.getValue(next) else "",
                if(phase=="ask" || phase=="scores")order.filter { it!=id || phase=="scores" }.map { players[it]+" • "+words[it] } else emptyList(),
                id in done)
        }
    }
}
