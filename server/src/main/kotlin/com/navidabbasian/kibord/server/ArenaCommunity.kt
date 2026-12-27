package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.*
import java.util.UUID

internal fun User.person(status: String = "", frame: String = "") = Person(username,displayName,status,frame,avatar)

internal fun ArenaStore.allowed(id: UUID): Boolean = ds.connection.use { c ->
    c.rows("select banned_until is null or banned_until<=now() from users where id=?",id) { it.getBoolean(1) }
        .singleOrNull() == true
}

internal fun ArenaStore.contacts(user: User): Contacts = ds.connection.use { c ->
    val peers = c.rows("""select username,display_name,accepted,sender=?,
        coalesce((select item from wardrobe where user_id=users.id and slot='rare' and active),avatar),case when sender=? then sender_group else recipient_group end,
        coalesce((select item from wardrobe where user_id=users.id and slot='badge' and active),'') from friends
        join users on id=case when sender=? then recipient else sender end where sender=? or recipient=? order by username""",
        user.id,user.id,user.id,user.id,user.id) {
        Triple(Person(it.getString(1),it.getString(2),frame=it.getString(7),avatar=it.getString(5),grouped=it.getBoolean(6)),it.getBoolean(3),it.getBoolean(4))
    }
    val blocked = c.rows("select username,display_name from blocks join users on id=target where owner=?",user.id) {
        Person(it.getString(1),it.getString(2))
    }
    // Only completed two-person matches. A team-mate is never counted as an opponent.
    val duels = if(peers.none { it.second }) emptyMap() else c.rows("""
        select u.username,count(*) filter(where me.won), count(*) filter(where them.won)
        from arena_players me join arena_matches m on m.id=me.match_id
        join arena_players them on them.match_id=m.id and them.user_id<>me.user_id
        join users u on u.id=them.user_id
        where me.user_id=? and not m.bots and m.reason<>?
          and (select count(*) from arena_players other where other.match_id=m.id)=2
          and m.game in ('DOOZ','BACKGAMMON')
        group by u.username""",user.id,AFK_REASON) {
        it.getString(1) to (it.getInt(2) to it.getInt(3))
    }.toMap()
    val recent=c.rows("""select u.username,u.display_name,coalesce((select item from wardrobe where user_id=u.id and slot='rare' and active),u.avatar),coalesce(w.item,'')
        from (select match_id from arena_players a join arena_matches m on a.match_id=m.id
              where a.user_id=? order by m.finished_at desc limit 25) latest
        join arena_players p using(match_id) join arena_matches m on m.id=p.match_id
        join users u on u.id=p.user_id left join wardrobe w on w.user_id=u.id and w.active and w.slot='badge'
        where u.id<>? and not u.is_guest and not exists(select 1 from blocks
            where (owner=? and target=u.id) or (owner=u.id and target=?))
        group by u.id,w.item order by max(m.finished_at) desc limit 10""",user.id,user.id,user.id,user.id) {
        Person(it.getString(1),it.getString(2),avatar=it.getString(3),frame=it.getString(4))
    }
    val hidden=c.rows("select hidden_presence from users where id=?",user.id){it.getBoolean(1)}.singleOrNull() ?: false
    Contacts(peers.filter { it.second }.map { (person,_,_) ->
        val stats=duels[person.username]
        person.copy(duelWins=stats?.first ?: 0,duelLosses=stats?.second ?: 0)
    },peers.filter { !it.second && !it.third }.map { it.first },
        blocked,peers.filter { !it.second && it.third }.map { it.first.username },recent,hidden)
}

internal fun ArenaStore.blocked(a: UUID,b: UUID) = ds.connection.use { c ->
    c.rows("select from blocks where (owner=? and target=?) or (owner=? and target=?)",a,b,b,a) { true }.isNotEmpty()
}

internal fun ArenaStore.community(user: User, target: User, command: Command) = ds.tx {
    val a = user.id
    val b = target.id
    require(a != b)
    when (command.op) {
        Op.GROUP -> {
            require(command.value in setOf("add","remove"))
            val enabled=command.value=="add"
            require(write("""update friends set sender_group=case when sender=? then ? else sender_group end,
                recipient_group=case when recipient=? then ? else recipient_group end
                where accepted and ((sender=? and recipient=?) or (sender=? and recipient=?))""",a,enabled,a,enabled,a,b,b,a)==1)
        }
        Op.FRIEND -> {
            require(!user.isGuest && !target.isGuest)
            require(rows("select from blocks where (owner=? and target=?) or (owner=? and target=?)",a,b,b,a) { true }.isEmpty())
            write("insert into friends(sender,recipient) values(?,?) on conflict do nothing",a,b)
        }
        Op.ACCEPT -> require(write("update friends set accepted=true where sender=? and recipient=?",b,a) == 1)
        Op.REMOVE, Op.BLOCK -> {
            write("delete from friends where (sender=? and recipient=?) or (sender=? and recipient=?)",a,b,b,a)
            if (command.op == Op.BLOCK) write("insert into blocks(owner,target) values(?,?) on conflict do nothing",a,b)
        }
        Op.UNBLOCK -> write("delete from blocks where owner=? and target=?",a,b)
        Op.REPORT -> {
            require(command.value in ArenaWire.reasons)
            write("insert into reports(reporter,target,context,reason) values(?,?,?,?) on conflict do nothing",
                a,b,command.id.ifBlank { "profile" },command.value)
        }
        else -> error("unsupported action")
    }
    Unit
}

internal fun ArenaStore.erase(user: User) = ds.tx {
    // Cascades clear only this account's private rows. Other players keep their scores.
    write("delete from dooz_matches where x_id=? or o_id=?", user.id,user.id)
    write("delete from dooz_ratings where user_id=?",user.id)
    check(write("delete from users where id=?",user.id)==1)
}
