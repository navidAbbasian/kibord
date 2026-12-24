package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.*
import java.util.UUID

internal fun User.person(status: String = "", frame: String = "") = Person(username,displayName,status,frame,avatar)

internal fun ArenaStore.allowed(id: UUID): Boolean = ds.connection.use { c ->
    c.rows("select banned_until is null or banned_until<=now() from users where id=?",id) { it.getBoolean(1) }
        .singleOrNull() == true
}

internal fun ArenaStore.contacts(user: User): Contacts = ds.connection.use { c ->
    val peers = c.rows("""select username,display_name,accepted,sender=?,avatar from friends
        join users on id=case when sender=? then recipient else sender end where sender=? or recipient=? order by username""",
        user.id,user.id,user.id,user.id) {
        Triple(Person(it.getString(1),it.getString(2),avatar=it.getString(5)),it.getBoolean(3),it.getBoolean(4))
    }
    val blocked = c.rows("select username,display_name from blocks join users on id=target where owner=?",user.id) {
        Person(it.getString(1),it.getString(2))
    }
    Contacts(peers.filter { it.second }.map { it.first },peers.filter { !it.second && !it.third }.map { it.first },
        blocked,peers.filter { !it.second && it.third }.map { it.first.username })
}

internal fun ArenaStore.blocked(a: UUID,b: UUID) = ds.connection.use { c ->
    c.rows("select from blocks where (owner=? and target=?) or (owner=? and target=?)",a,b,b,a) { true }.isNotEmpty()
}

internal fun ArenaStore.community(user: User, target: User, command: Command) = ds.tx {
    val a = user.id
    val b = target.id
    require(a != b)
    when (command.op) {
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
