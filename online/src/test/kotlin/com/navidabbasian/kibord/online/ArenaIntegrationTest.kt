package com.navidabbasian.kibord.online

import com.navidabbasian.kibord.protocol.*
import com.navidabbasian.kibord.server.ServerConfig
import com.navidabbasian.kibord.server.productionDeps
import com.navidabbasian.kibord.server.module
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Assume.assumeNotNull
import com.navidabbasian.kibord.games.khaj.KhajRules
import org.junit.Test
import com.navidabbasian.kibord.server.Db
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/** Same Android transport and Ktor routes as production, against an isolated test schema. */
class ArenaIntegrationTest {
    private suspend fun ArenaSocket.until(matches: (ArenaState)->Boolean) = withTimeout(8_000) {
        var next = checkNotNull(receive())
        while (!matches(next)) {
            check(!next.terminal) { next.note.orEmpty() }
            next = checkNotNull(receive())
        }
        next
    }

    @Test fun rankedRoomsRealDiceHiddenHandsAndReconnect() = runBlocking {
        val url = System.getenv("TEST_DB_URL")
        assumeNotNull(url)
        val schema = "arena_test_"+UUID.randomUUID().toString().replace("-","")
        val config = ServerConfig(0,requireNotNull(url),System.getenv("TEST_DB_USER") ?: "postgres",
            System.getenv("TEST_DB_PASSWORD") ?: "","x".repeat(48))
        Db.dataSource(config).use { pool ->
            pool.connection.use { c -> c.createStatement().use { it.execute("create schema $schema") } }
        }
        val suffix = if ('?' in url) "&" else "?"
        val ds = Db.dataSource(config.copy(dbUrl = url+suffix+"currentSchema="+schema))
        try {
            val deps = productionDeps(config,ds)
            val server = embeddedServer(Netty,port=0,host="127.0.0.1") { module(deps) }.start(wait=false)
            val sockets = mutableListOf<ArenaSocket>()
            try {
                val port = server.engine.resolvedConnectors().single().port
                val api = AccountApi { URL("http://127.0.0.1:$port"+it.file).openConnection() as HttpURLConnection }
                val users = List(4) { api.register(RegisterRequest("person$it","test-only","p$it")) }
                fun connect(i: Int) = ArenaSocket(users[i].token,"ws://127.0.0.1:$port/ws/v2")
                users.indices.forEach { index ->
                    sockets += connect(index)
                    val lobby = sockets.last().until { it.wallet.played==0 && !it.terminal }
                    assertTrue(lobby.modernCards)
                    assertTrue(lobby.extendedCards)
                    assertTrue(lobby.variantsEnabled)
                }
                // An invited player reconnects using the account, without reusing the spent code.
                run {
                    val host=sockets[0]
                    val guest=sockets[1]
                    host.send(Command(Op.FRIEND,target="person1"))
                    guest.until { it.contacts.requests.any { p -> p.username=="person0" } }
                    guest.send(Command(Op.ACCEPT,target="person0"))
                    host.until { it.contacts.friends.any { p -> p.username=="person1" } }
                    host.send(Command(Op.HOST,GameKind.HAFT,3))
                    val room=host.until { it.queue!=null }.queue!!.room
                    host.send(Command(Op.INVITE,target="person1"))
                    val invitation=guest.until { it.invitations.isNotEmpty() }.invitations.single()
                    guest.send(Command(Op.JOIN,value=invitation.code))
                    host.until { it.queue?.ready==2 }
                    sockets[2].send(Command(Op.JOIN,value=room))
                    val initial=guest.until { it.match!=null }.match!!
                    guest.close()
                    host.until { it.match?.paused!=null }
                    val back=connect(1)
                    sockets[1]=back
                    val live=back.until { it.match?.id==initial.id }.match!!
                    assertEquals(initial.seat,live.seat)
                    assertEquals(initial.scene.seven,live.scene.seven)
                    host.until { it.match?.id==initial.id && it.match?.paused==null }
                    back.send(Command(Op.QUICK,id=initial.id,value=ArenaWire.phrases.first()))
                    host.until { it.match?.chat?.isNotEmpty()==true }
                    back.send(Command(Op.RESIGN,id=initial.id))
                    sockets.take(3).forEach { client ->
                        client.until { it.match?.result!=null }
                        client.send(Command(Op.LEAVE,id=initial.id))
                        client.until { it.match==null }
                    }
                }
                for (variant in GameVariant.entries.filter { it.game!=null }) {
                    // Each room opens, plays and closes on the same socket. Respect the 40/5s server budget.
                    delay(500)
                    val kind=variant.game!!
                    val size=if(variant==GameVariant.RELAY) 4 else kind.defaultSeats
                    val goal=kind.goals(size).last()
                    val players=sockets.take(size)
                    players.first().send(Command(Op.HOST,kind,size,variant=variant,goal=goal))
                    val room=players.first().until { it.queue?.variant==variant }.queue!!
                    assertEquals(goal,room.goal)
                    players.drop(1).forEach { it.send(Command(Op.JOIN,value=room.room)) }
                    val views=players.map { it.until { s-> s.match?.variant==variant }.match!! }
                    assertTrue(views.all { it.id==views.first().id && it.goal==goal })
                    players.first().send(Command(Op.RESIGN,id=views.first().id))
                    players.forEach { player ->
                        player.until { it.match?.result!=null }
                        player.send(Command(Op.LEAVE,id=views.first().id))
                        player.until { it.match==null }
                    }
                }
                val games = listOf(GameKind.BACKGAMMON to 2, GameKind.LUDO to 2, GameKind.UNO to 2,
                    GameKind.HOKM to 2, GameKind.HOKM to 3, GameKind.HOKM to 4, GameKind.SHELEM to 4,
                    GameKind.KHAJ to 2, GameKind.KHAJ to 4, GameKind.HAFT to 3, GameKind.JARIME to 4)
                for ((kind,count) in games) {
                    val players = sockets.take(count).toMutableList()
                    players.forEach { it.send(Command(Op.QUEUE,kind,count,ranked=true)) }
                    // An opening draw penalty temporarily hides moves on every seat.
                    val views = players.map { socket ->
                        socket.until { it.match?.let { game -> game.game==kind && game.breakMillis==0 } == true }.match!!
                    }
                    assertEquals(1,views.map { it.id }.distinct().size)
                    assertTrue(views.all { it.ranked && it.players.none { p -> p.username.isEmpty() } })
                    val turn = views.indexOfFirst { it.seat==it.turn }
                    val actor = players[turn]
                    val initial = views[turn]
                    val id = initial.id
                    assertTrue(views.filter { it.seat!=it.turn }.all { it.scene.moves.isEmpty() })
                    run {
                        val missing = (turn+1)%count
                        players[missing].close()
                        actor.until { it.match?.paused!=null }
                        delay(15_000)
                        sockets[missing] = connect(missing)
                        players[missing] = sockets[missing]
                        val rejoined = players[missing].until { it.match?.id==id }.match!!
                        assertEquals(views[missing].seat,rejoined.seat)
                        assertEquals(views[missing].scene,rejoined.scene)
                        assertEquals(views[missing].seq,rejoined.seq)
                        actor.until { it.match?.paused==null }
                    }
                    val choice=initial.scene.moves.first()
                    if (kind==GameKind.HOKM) assertEquals(count,initial.scene.hokm!!.seats.size)
                    val target = initial.scene.khaj?.let { view ->
                        KhajRules.choices(initial.scene.cards.first(),view.table).first().joinToString(",") { it.id }
                    }.orEmpty()
                    actor.send(Command(Op.PLAY,id=id,seq=1,value=choice.key,target=target))
                    val after=players.map { it.until { s -> s.match?.seq==1 }.match!! }
                    assertTrue(after.all { it.id==id && it.turn==after.first().turn })
                    if (choice.key=="roll") after.forEach {
                        assertTrue(FairRoll.verify(initial.scene.commitment!!,it.scene.proof!!))
                    }
                    actor.send(Command(Op.RESIGN,id=id))
                    val finals=players.map { it.until { s -> s.match?.result!=null }.match!!.result!! }
                    assertTrue(finals.all { it.winners==finals.first().winners })
                    assertTrue(finals[turn].delta!! < 0)
                    if(kind==GameKind.HOKM && count<4) assertEquals(count-1,finals[turn].winners.size)
                    assertEquals(0,finals[turn].coins)
                    players.forEach { s ->
                        s.send(Command(Op.LEAVE,id=id))
                        s.until { it.match==null }
                    }
                }
            } finally {
                sockets.forEach { it.close() }
                server.stop(100,1000)
            }
        } finally {
            ds.use { it.connection.use { c -> c.createStatement().use { st -> st.execute("drop schema $schema cascade") } } }
        }
    }
}
