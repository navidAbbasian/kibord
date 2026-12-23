package com.navidabbasian.kibord.online

import com.navidabbasian.kibord.protocol.*
import com.navidabbasian.kibord.server.Deps
import com.navidabbasian.kibord.server.InMemoryUserRepository
import com.navidabbasian.kibord.server.ServerConfig
import com.navidabbasian.kibord.server.module
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL

class DoozIntegrationTest {
    private suspend fun DoozSocket.awaitState(predicate: (DoozState) -> Boolean) = withTimeout(6_000) {
        var state = checkNotNull(receive())
        while (!predicate(state)) {
            check(state.error == null) { state.error.orEmpty() }
            state = checkNotNull(receive())
        }
        state
    }

    @Test fun twoAndroidSocketsRankedWinWithFifteenSecondDisconnect() = runBlocking {
        val deps = Deps(ServerConfig(0, "", "", "", "x".repeat(48)), InMemoryUserRepository())
        val server = embeddedServer(Netty, port = 0, host = "127.0.0.1") {
            module(deps)
        }.start(wait = false)
        val sockets = mutableListOf<DoozSocket>()
        try {
            val port = server.engine.resolvedConnectors().single().port
            val api = AccountApi { url ->
                URL("http://127.0.0.1:$port" + url.file).openConnection() as HttpURLConnection
            }
            val users = listOf("ali_1", "sara_2").map { api.register(RegisterRequest(it, "test-only", it)) }
            fun connect(i: Int) = DoozSocket(users[i].token, "ws://127.0.0.1:$port/ws/v1").also(sockets::add)
            val first = connect(0)
            val second = connect(1)
            for (p in listOf(first, second)) {
                p.awaitState { it.score == DoozScore() && it.error == null }
                assertTrue(p.send(DoozRequest.Queue(true)))
            }
            val match = first.awaitState { it.match != null }.match!!
            assertEquals(match.id, second.awaitState { it.match != null }.match!!.id)
            val x = if (match.myMark == "X") first else second
            var o = if (x === first) second else first
            x.send(DoozRequest.Move(match.id, 1, 0))
            o.awaitState { it.match?.board == "X........" }
            o.close()
            x.awaitState { it.match?.opponentOffline == true }
            delay(15_000)
            o = connect(if (x === first) 1 else 0)
            val resumed = o.awaitState { it.match?.id == match.id }.match!!
            assertEquals("X........", resumed.board)
            assertFalse(resumed.opponentOffline)
            assertTrue(resumed.seconds >= 25)
            x.awaitState { it.match?.opponentOffline == false && it.match?.seq == 1 }
            for ((i, cell) in listOf(3, 1, 4, 2).withIndex()) {
                val turn = if (i % 2 == 0) o else x
                assertTrue(turn.send(DoozRequest.Move(match.id, i + 2, cell)))
                val a = x.awaitState { it.match?.seq == i + 2 }
                val b = o.awaitState { it.match?.seq == i + 2 }
                assertEquals(a.match!!.board, b.match!!.board)
                if (i == 3) {
                    assertEquals(20, a.match!!.result!!.delta)
                    assertEquals(-20, b.match!!.result!!.delta)
                    assertEquals(DoozScore(1220, 1), a.score)
                    assertEquals(DoozScore(1180, 1), b.score)
                }
            }
            x.send(DoozRequest.Leave(match.id))
            x.awaitState { it.match == null }
            x.send(DoozRequest.Ranks(true))
            val table = x.awaitState { it.table != null }.table!!
            assertTrue(table.rows.isEmpty())
            assertEquals(DoozScore(1220, 1), table.mine!!.score)
        } finally {
            sockets.forEach { it.close() }
            server.stop(100, 1_000)
        }
    }
}
