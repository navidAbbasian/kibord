package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import org.junit.Test
import org.junit.Assert.assertEquals

class RoundHistoryTest {
    @Test fun identityRoomHidesOwnWordAndRejectsLateJoin(){
        var t=0L
        val rooms=IdentityRooms{t}
        val (a,b,c)=List(3){User(java.util.UUID.randomUUID(),"user$it","player$it",false)}
        val code=rooms.act(a,IdentityAction("create")).code
        rooms.act(b,IdentityAction("join",code))
        rooms.act(a,IdentityAction("start",code))
        assertEquals(true,runCatching { rooms.act(c,IdentityAction("join",code)) }.isFailure)
        rooms.act(a,IdentityAction("word",code,"book",round=1))
        val view=rooms.act(b,IdentityAction("word",code,"chair",round=1))
        assertEquals(listOf("player0 • chair"),view.others)
        rooms.act(a,IdentityAction("solved",code,round=1,remaining=10))
        assertEquals(listOf(10,0),rooms.act(b,IdentityAction("pass",code,round=1,remaining=10)).scores)
        t=3600001L
        assertEquals(true,runCatching { rooms.act(a,IdentityAction("view",code)) }.isFailure)
    }

    @Test fun privateScenesSurviveReplay() {
        for(game in GameKind.entries) for(size in game.sizes) for(mode in game.variants.filter { it.fits(size) }) {
            val names=List(size){"p$it"}
            val h=RoundHistory()
            val r=h.create(game,names,mode,game.defaultGoal(size),false)
            repeat(12) {
                if(r.winners==null) h.apply(r,RoundEvent(when {
                    r is PenaltyRound && r.pendingPlacement -> "settle"
                    game.party -> "practice"
                    else -> "bot"
                }))
            }
            val copy=Json.decodeFromString<RoundHistory>(Json.encodeToString(h))
                .create(game,names,mode,game.defaultGoal(size),true)
            for(i in names.indices)assertEquals("$game $size $mode $i",Json.encodeToString(r.view(i)),Json.encodeToString(copy.view(i)))
        }
    }
}
