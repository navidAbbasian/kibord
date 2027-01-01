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
import okhttp3.RequestBody.Companion.toRequestBody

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
                // Android bearer transport and browser cookie transport must share the same arena.
                run {
                    val http = okhttp3.OkHttpClient()
                    val origin = "https://play.filamid.ir"
                    fun guest(site:String) = http.newCall(okhttp3.Request.Builder()
                        .url("http://127.0.0.1:$port/api/v1/auth/guest")
                        .header("X-KiBord-Web","1").header("Origin",site)
                        .post("{}".toRequestBody()).build()).execute()
                    guest("https://example.org").use { assertEquals(403,it.code) }
                    val cookie = guest(origin).use {
                        assertEquals(201,it.code)
                        assertFalse(it.body!!.string().contains("\"token\""))
                        val header = checkNotNull(it.header("Set-Cookie"))
                        assertTrue(header.startsWith("__Host-kibord=") && header.contains("Secure") && header.contains("HttpOnly"))
                        header.substringBefore(';')
                    }
                    val inbox = kotlinx.coroutines.channels.Channel<ArenaState>(64)
                    val browser = http.newWebSocket(okhttp3.Request.Builder()
                        .url("ws://127.0.0.1:$port/ws/v2?client=web&cards=1&process=${UUID.randomUUID()}&generation=1")
                        .header("Origin",origin).header("Cookie",cookie).build(),object:okhttp3.WebSocketListener(){
                            override fun onMessage(webSocket:okhttp3.WebSocket,text:String) {
                                inbox.trySend(ArenaWire.state(text))
                            }
                        })
                    suspend fun web(test:(ArenaState)->Boolean) = withTimeout(8000) {
                        var frame=inbox.receive()
                        while(!test(frame)) frame=inbox.receive()
                        frame
                    }
                    try {
                        web { !it.terminal }
                        val phone = sockets[3]
                        for(op in listOf(Op.HOST,Op.JOIN,Op.QUEUE)) {
                            if(op==Op.HOST) {
                                browser.send(ArenaWire.encode(Command(Op.HOST,goal=3)))
                                phone.send(Command(Op.JOIN,value=web { it.queue!=null }.queue!!.room))
                            } else if(op==Op.JOIN) {
                                phone.send(Command(Op.HOST))
                                browser.send(ArenaWire.encode(Command(Op.JOIN,value=phone.until { it.queue!=null }.queue!!.room)))
                            } else {
                                phone.send(Command(Op.QUEUE))
                                browser.send(ArenaWire.encode(Command(Op.QUEUE)))
                            }
                            var a=phone.until { it.match!=null }.match!!
                            var b=web { it.match?.id==a.id }.match!!
                            assertEquals(if(op==Op.HOST) 3 else 1,b.goal)
                            assertNotEquals(a.seat,b.seat)
                            if(op==Op.HOST) phone.send(Command(Op.RESIGN,id=a.id))
                            else for(cell in listOf(0,3,1,4,2)) {
                                val seq=a.seq+1
                                val cmd=Command(Op.PLAY,id=a.id,seq=seq,value=cell.toString())
                                if(a.seat==a.turn) phone.send(cmd) else browser.send(ArenaWire.encode(cmd))
                                a=phone.until { it.match?.seq==seq }.match!!
                                b=web { it.match?.seq==seq }.match!!
                                assertEquals(a.scene.dooz,b.scene.dooz)
                            }
                            if(a.result==null) a=phone.until { it.match?.result!=null }.match!!
                            if(b.result==null) b=web { it.match?.result!=null }.match!!
                            assertEquals(a.result!!.winners,b.result!!.winners)
                            phone.send(Command(Op.LEAVE,id=a.id))
                            browser.send(ArenaWire.encode(Command(Op.LEAVE,id=b.id)))
                            phone.until { it.match==null }
                            web { it.match==null }
                        }
                        val games = listOf(GameKind.UNO,GameKind.HOKM,GameKind.SHELEM,
                            GameKind.KHAJ,GameKind.HAFT,GameKind.JARIME)
                        fun submit(cmd:Command) = assertTrue(browser.send(ArenaWire.encode(cmd)))
                        for(game in games) for(variant in game.variants) {
                            val sizes = when(game) {
                                GameKind.HOKM,GameKind.KHAJ -> game.sizes
                                GameKind.JARIME -> listOf(10)
                                GameKind.HAFT -> listOf(6)
                                else -> listOf(if(variant.fits(game.defaultSeats)) game.defaultSeats else 4)
                            }
                            for(size in sizes) {
                                // Keep the production move limiter enabled across rounds.
                                delay(720)
                                val goal = game.goals(size).last()
                                submit(Command(Op.HOST,game,size,variant=variant,goal=goal))
                                val room=web { it.queue!=null }.queue!!
                                phone.send(Command(Op.JOIN,value=room.room))
                                if(size>2) {
                                    web { it.queue?.ready==2 }
                                    submit(Command(Op.FILL))
                                }
                                val a=phone.until { it.match!=null }.match!!
                                val b=web { it.match?.id==a.id }.match!!
                                for(view in listOf(a,b)) {
                                    assertEquals(game,view.game)
                                    assertEquals(variant,view.variant)
                                    assertEquals(size,view.players.size)
                                    assertEquals(goal,view.goal)
                                    if(view.turn!=view.seat) assertTrue(view.scene.moves.isEmpty())
                                }
                                assertNotEquals(a.seat,b.seat)
                                fun privateIds(scene:Scene) = (scene.seven?.hand?:scene.cards).map { it.id } +
                                    scene.colors.map { it.id.toString() }
                                assertTrue(privateIds(a.scene).intersect(privateIds(b.scene).toSet()).isEmpty())
                                if(game==GameKind.JARIME) assertEquals(16,b.scene.fineTable!!.center.size)
                                phone.send(Command(Op.RESIGN,id=a.id))
                                phone.until { it.match?.result!=null }
                                web { it.match?.result!=null }
                                phone.send(Command(Op.LEAVE,id=a.id))
                                submit(Command(Op.LEAVE,id=a.id))
                                phone.until { it.match==null }
                                web { it.match==null }
                            }
                        }
                    } finally {
                        browser.close(1000,null)
                        http.dispatcher.executorService.shutdown()
                        http.connectionPool.evictAll()
                    }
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
                        // Backgammon keeps the active seat's clock running across disconnects.
                        if (kind != GameKind.BACKGAMMON) actor.until { it.match?.paused!=null }
                        delay(15_000)
                        sockets[missing] = connect(missing)
                        players[missing] = sockets[missing]
                        val rejoined = players[missing].until { it.match?.id==id }.match!!
                        if (kind == GameKind.BACKGAMMON) {
                            assertNull(rejoined.paused)
                            assertEquals(2, rejoined.clocks.size)
                            // Matchmaking shuffles seats independently of socket order.
                            val activeSeat = initial.turn
                            val idleSeat = views[missing].seat
                            assertTrue(rejoined.clocks[activeSeat] < initial.clocks[activeSeat])
                            assertEquals(initial.clocks[idleSeat], rejoined.clocks[idleSeat])
                        }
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
