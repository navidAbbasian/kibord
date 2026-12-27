package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.sql.Connection
import java.util.UUID

@Serializable
internal data class Cup(val id:String,val game:GameKind,val names:List<String>,val rounds:List<List<String>>,
    val wins:Map<String,String> = emptyMap()) {
    val current get()=rounds.last()
    val done get()=current.size==1
    fun rival(name:String):String? {
        val i=current.indexOf(name)
        return if(i<0 || done || name in wins) null else current[i xor 1]
    }
    fun result(winner:String,loser:String):Cup {
        require(rival(winner)==loser)
        val scores=wins+mapOf(winner to winner,loser to winner)
        return if(current.all { it in scores })
            copy(wins=emptyMap(),rounds=rounds+listOf(current.chunked(2).map { scores.getValue(it.first()) }))
        else copy(wins=scores)
    }
    fun lines()=buildList {
        add("جام دوستان • "+game.title)
        rounds.forEachIndexed { index,players ->
            if(players.size==1)add("قهرمان • "+players.single())
            else {
                add("دور "+(index+1))
                players.chunked(2).forEachIndexed { i,pair ->
                    val winner=rounds.getOrNull(index+1)?.get(i) ?: wins[pair.first()]
                    add(pair.joinToString(" × ")+(winner?.let { " ← $it" } ?: ""))
                }
            }
        }
    }
}

internal fun ArenaStore.cup(player:UUID):Cup?=ds.connection.use { c ->
    c.rows("select bracket from cups join cup_players on cup=id where player=?",player) {
        Json.decodeFromString<Cup>(it.getString(1))
    }.singleOrNull()
}

internal fun ArenaStore.createCup(game:GameKind,users:List<User>)=ds.tx {
    require(users.size in listOf(4,8,16) && users.none { it.isGuest } && game in listOf(GameKind.DOOZ,GameKind.BACKGAMMON))
    val names=users.map { it.username }
    val id=UUID.randomUUID()
    val cup=Cup(id.toString(),game,names,listOf(names.shuffled(shuffle)))
    write("insert into cups(id,bracket) values(?,?)",id,Json.encodeToString(cup))
    users.sortedBy { it.id }.forEach { write("insert into cup_players(player,cup) values(?,?)",it.id,id) }
    cup
}

internal fun Connection.advanceCup(m:Completed) {
    val id=m.cupId ?: return
    val cup=rows("select bracket from cups where id=? for update",id) {
        Json.decodeFromString<Cup>(it.getString(1))
    }.singleOrNull() ?: return
    require(cup.game==m.kind && m.members.size==2 && !m.practice)
    val winner=m.winners.singleOrNull() ?: m.inactive?.let { 1-it } ?: return
    val next=cup.result(m.members[winner]!!.username,m.members[1-winner]!!.username)
    write("update cups set bracket=? where id=?",Json.encodeToString(next),id)
}
