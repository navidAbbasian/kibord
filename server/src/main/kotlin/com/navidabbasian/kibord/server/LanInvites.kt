package com.navidabbasian.kibord.server

import kotlinx.serialization.Serializable
import java.security.SecureRandom
import io.ktor.websocket.*
import io.ktor.server.websocket.DefaultWebSocketServerSession
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.CompletableDeferred

// Temporary rendezvous only. Words, votes, names and scores never pass through this service.
@Serializable
internal data class LanSignal(val op:String, val code:String="", val token:String="", val id:String="", val sdp:String="")

internal class LanInvites(private val clock:()->Long = System::currentTimeMillis) {
    private val random=SecureRandom()
    private fun key(n:Int)=buildString { repeat(n){append("ABCDEFGHJKLMNPQRSTUVWXYZ23456789"[random.nextInt(32)])} }
    private class Peer(val token:String,val offer:String,val expires:Long,var answer:String=""){
        val host=CompletableDeferred<DefaultWebSocketServerSession>()
        val guest=CompletableDeferred<DefaultWebSocketServerSession>()
    }
    private class Room(val secret:String,var expires:Long,val peers:MutableMap<String,Peer> = linkedMapOf())
    private val rooms=mutableMapOf<String,Room>()

    @Synchronized fun clean(){
        val now=clock()
        rooms.values.removeIf{ it.expires<=now }
        rooms.values.forEach{ r->r.peers.values.removeIf{it.expires<=now} }
    }

    @Synchronized fun signal(m:LanSignal):Map<String,String>? {
        val now=clock()
        val ok=mapOf("ok" to "1")
        if(m.op=="create"){
            clean()
            if(rooms.size>=512)return null
            var code=key(7)
            while(code in rooms)code=key(7)
            val host=key(28)
            rooms[code]=Room(host,now+120_000)
            return mapOf("code" to code,"token" to host)
        }
        val room=rooms[m.code]?.takeIf{it.expires>now}?:return null
        room.peers.values.removeIf{it.expires<=now}
        if(m.op=="offer"){
            if(room.peers.size>=24||(m.sdp!="bridge"&&!valid(m.sdp)))return null
            val id=key(12)
            val token=key(28)
            room.peers[id]=Peer(token,m.sdp,now+45_000)
            return mapOf("id" to id,"token" to token)
        }
        if(m.op=="read"){
            val peer=room.peers[m.id]?.takeIf{it.token==m.token}?:return null
            return mapOf("sdp" to peer.answer)
        }
        if(m.token!=room.secret)return null
        return when(m.op){
            "poll" -> {
                room.expires=now+120_000
                val next=room.peers.entries.firstOrNull{it.value.answer.isEmpty()}?:return ok
                mapOf("id" to next.key,"sdp" to next.value.offer)
            }
            "answer" -> {
                val peer=room.peers[m.id]?:return null
                if(m.sdp!="bridge"&&!valid(m.sdp))return null
                peer.answer=m.sdp
                ok
            }
            "close" -> { rooms.remove(m.code);ok }
            else -> null
        }
    }

    // A one-to-one fallback for browsers that withhold local ICE addresses.
    // The host and guest each authenticate once, outside the URL and access logs.
    private fun pair(auth:List<String>,socket:DefaultWebSocketServerSession) = synchronized(this) {
        if(auth.size!=3)return@synchronized null
        val room=rooms[auth[0]]?:return@synchronized null
        val peer=room.peers[auth[1]]?:return@synchronized null
        if(peer.expires<=clock()||peer.offer!="bridge")return@synchronized null
        when(auth[2]){
            room.secret -> if(peer.host.complete(socket))peer.guest else null
            peer.token -> if(peer.guest.complete(socket))peer.host else null
            else -> null
        }
    }

    suspend fun bridge(socket:DefaultWebSocketServerSession) {
        val auth=withTimeoutOrNull(5000){(socket.incoming.receive() as? Frame.Text)?.readText()}?:return
        val pending=pair(auth.split(':'),socket)?:return
        val other=withTimeoutOrNull(25_000){pending.await()}?:return
        try {
            socket.send(Frame.Text("ready"))
            val limiter=RateLimiter(120,10_000)
            for(frame in socket.incoming){
                if(frame !is Frame.Text||!limiter.allow("channel"))break
                other.send(Frame.Text(frame.readText()))
            }
        }finally{other.close()}
    }

    private fun valid(sdp:String)=sdp.length in 1..8192 && sdp.startsWith("v=0") &&
        sdp.lineSequence().filter{it.startsWith("m=")}.toList().let{it.size==1&&it.single().startsWith("m=application ")} &&
        sdp.lineSequence().filter{it.startsWith("a=candidate:")}.all{" typ host" in it}
}
