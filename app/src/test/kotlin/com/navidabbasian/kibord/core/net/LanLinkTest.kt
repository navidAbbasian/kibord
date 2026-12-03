package com.navidabbasian.kibord.core.net

import com.navidabbasian.kibord.core.net.lan.LanClient
import com.navidabbasian.kibord.core.net.lan.LanServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.AfterClass
import org.junit.BeforeClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** تست یکپارچه‌ی سوکت‌های واقعی روی localhost — بدون گوشی. */
@OptIn(ExperimentalCoroutinesApi::class)
class LanLinkTest {

    private lateinit var scope: CoroutineScope
    private val servers = mutableListOf<LanServer<String>>()
    private val clients = mutableListOf<LanClient<String>>()

    companion object {
        @JvmStatic @BeforeClass fun mainOn() { Dispatchers.setMain(Dispatchers.Unconfined) }
        @JvmStatic @AfterClass fun mainOff() { Dispatchers.resetMain() }
    }

    @Before fun setUp() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    @After fun tearDown() {
        clients.forEach { it.close() }
        servers.forEach { it.stop() }
        if (::scope.isInitialized) scope.cancel()
    }

    private class Host {
        val joined = CopyOnWriteArrayList<String>()
        val commands = CopyOnWriteArrayList<Pair<String, String>>()
        val left = CopyOnWriteArrayList<String>()
        val cmdLatch = CountDownLatch(1)
        val leftLatch = CountDownLatch(1)
    }

    private fun startServer(h: Host, accept: (String) -> String? = { null }, state: (String) -> String? = { null }): LanServer<String> {
        val s = LanServer<String>(
            scope = scope,
            encode = { it },
            decode = { it },
            onClientJoin = { n -> accept(n).also { if (it == null) h.joined += n } },
            onCommand = { n, m -> h.commands += n to m; h.cmdLatch.countDown() },
            onClientDisconnected = { n -> h.left += n; h.leftLatch.countDown() },
            latestStateFor = state,
        )
        assertTrue("server must bind a port", s.start())
        servers += s
        return s
    }

    private class Guest(val client: LanClient<String>) {
        val inbox = CopyOnWriteArrayList<String>()
        val msgLatch = CountDownLatch(1)
        val result = AtomicReference<String?>("pending")
        val resultLatch = CountDownLatch(1)
        val dropLatch = CountDownLatch(1)
    }

    private fun guest(server: LanServer<String>, name: String): Guest {
        lateinit var g: Guest
        val c = LanClient<String>(
            scope = scope,
            encode = { it },
            decode = { it },
            onMessage = { g.inbox += it; g.msgLatch.countDown() },
            onDisconnected = { g.dropLatch.countDown() },
        )
        g = Guest(c)
        clients += c
        c.connect("127.0.0.1", server.port, name) { r -> g.result.set(r); g.resultLatch.countDown() }
        return g
    }

    private fun CountDownLatch.await5() = assertTrue("timed out", await(5, TimeUnit.SECONDS))

    @Test fun guestJoinsAndCommandReachesHost() {
        val h = Host()
        val s = startServer(h)
        val g = guest(s, "علی")
        g.resultLatch.await5()
        assertNull(g.result.get())
        g.client.send("play:7")
        h.cmdLatch.await5()
        assertEquals("علی" to "play:7", h.commands.single())
        assertEquals(listOf("علی"), h.joined.toList())
    }

    @Test fun rejectedJoinReportsServerError() {
        val h = Host()
        val s = startServer(h, accept = { "اسم تکراری است" })
        val g = guest(s, "علی")
        g.resultLatch.await5()
        assertEquals("اسم تکراری است", g.result.get())
        assertTrue(h.joined.isEmpty())
    }

    @Test fun newGuestImmediatelyGetsLatestState() {
        val h = Host()
        val s = startServer(h, state = { "state-for-$it" })
        val g = guest(s, "سارا")
        g.msgLatch.await5()
        assertEquals("state-for-سارا", g.inbox.first())
    }

    @Test fun broadcastAndTargetedSendReachRightGuests() {
        val h = Host()
        val s = startServer(h)
        val a = guest(s, "الف"); a.resultLatch.await5()
        val b = guest(s, "ب"); b.resultLatch.await5()
        s.sendTo("الف", "secret-for-alef")
        a.msgLatch.await5()
        assertEquals(listOf("secret-for-alef"), a.inbox.toList())
        assertTrue("targeted message must not leak to other guest", b.inbox.isEmpty())
        s.broadcast("all")
        Thread.sleep(500)
        assertTrue(a.inbox.contains("all"))
        assertTrue(b.inbox.contains("all"))
    }

    @Test fun guestDisconnectIsReportedToHost() {
        val h = Host()
        val s = startServer(h)
        val g = guest(s, "علی")
        g.resultLatch.await5()
        g.client.close()
        h.leftLatch.await5()
        assertEquals(listOf("علی"), h.left.toList())
    }

    @Test fun hostStopDropsGuest() {
        val h = Host()
        val s = startServer(h)
        val g = guest(s, "علی")
        g.resultLatch.await5()
        val deadline = System.currentTimeMillis() + 5000
        while (h.joined.isEmpty() && System.currentTimeMillis() < deadline) Thread.sleep(10)
        s.stop()
        g.dropLatch.await5()
    }

    @Test fun connectToDeadPortFailsGracefully() {
        val h = Host()
        val s = startServer(h)
        val port = s.port
        s.stop()
        var result: String? = null
        val latch = CountDownLatch(1)
        val c = LanClient<String>(scope, { it }, { it }, {}, {})
        clients += c
        c.connect("127.0.0.1", port, "x") { result = it; latch.countDown() }
        latch.await5()
        assertTrue(result != null)
    }
}
