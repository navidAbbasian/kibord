package com.navidabbasian.kibord.core.net

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList

/**
 * جریان کامل NetSession روی سوکت‌های واقعیِ localhost با Robolectric:
 * میزبانی، پیوستن، رد شدن ورود، فرمان مهمان، پخش وضعیت به مهمان‌ها (هر کس عکس خودش)
 * و خروج. شبکه‌ی اینترنتی (Supabase) این‌جا نیست.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NetSessionTest {

    companion object {
        @JvmStatic @BeforeClass fun mainOn() { Dispatchers.setMain(Dispatchers.Unconfined) }
        @JvmStatic @AfterClass fun mainOff() { Dispatchers.resetMain() }
    }

    private lateinit var app: Application
    private lateinit var scope: CoroutineScope
    private val sessions = mutableListOf<NetSession<String>>()

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    @After fun tearDown() {
        sessions.forEach { it.release() }
        scope.cancel()
    }

    private class HostRec(val acceptError: (String) -> String? = { null }) : NetSession.HostCallbacks<String> {
        val joins = CopyOnWriteArrayList<String>()
        val commands = CopyOnWriteArrayList<Pair<String, String>>()
        val left = CopyOnWriteArrayList<String>()
        @Volatile var ready = 0
        @Volatile var failed = 0
        override fun acceptJoin(name: String): String? = acceptError(name).also { if (it == null) joins += name }
        override fun onCommand(name: String, msg: String) { commands += name to msg }
        override fun onDisconnected(name: String) { left += name }
        override fun stateFor(name: String): String? = "state-for-${name.ifBlank { "disk" }}"
        override fun onRoomReady() { ready++ }
        override fun onResumeHost(stored: com.navidabbasian.kibord.core.net.online.StoredOnlineRoom, decoded: String?) {}
        override fun onRoomFailed() { failed++ }
    }

    private class GuestRec : NetSession.GuestCallbacks<String> {
        val inbox = CopyOnWriteArrayList<String>()
        override fun onMessage(msg: String) { inbox += msg }
    }

    private fun newSession(id: String, host: HostRec = HostRec(), guest: GuestRec = GuestRec()): Triple<NetSession<String>, HostRec, GuestRec> {
        val s = NetSession(app, scope, id, { it }, { it }, host, guest)
        sessions += s
        return Triple(s, host, guest)
    }

    private fun <T> await(timeoutMs: Long = 5000, probe: () -> T?): T {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            probe()?.let { return it }
            Thread.sleep(20)
        }
        throw AssertionError("timed out")
    }

    /** میزبانی LAN و پیوستنِ یک مهمان؛ مهمان و میزبان دو NetSession جدا هستند */
    private fun hostAndJoin(name: String = "مهمان"): Pair<Triple<NetSession<String>, HostRec, GuestRec>, Triple<NetSession<String>, HostRec, GuestRec>> {
        val host = newSession("testgame")
        host.first.setMyName("میزبان")
        assertTrue(host.first.hostLan())
        val guest = newSession("testgame")
        guest.first.setMyName(name)
        guest.first.joinLan("127.0.0.1", portOf(host.first))
        await { if (guest.first.current.isClient) true else null }
        return host to guest
    }

    /** پورت LAN میزبان از روی وضعیت داخلی NetSession (reflection روی LanServer) */
    private fun portOf(s: NetSession<String>): Int {
        val f = NetSession::class.java.getDeclaredField("server").apply { isAccessible = true }
        val srv = f.get(s) as com.navidabbasian.kibord.core.net.lan.LanServer<*>
        return srv.port
    }

    @Test fun hostLanBecomesHostAndSignalsRoomReady() {
        val (s, h, _) = newSession("g1")
        s.setMyName("  علی  ")
        assertTrue(s.hostLan())
        assertTrue(s.current.isHost)
        assertEquals("علی", s.current.myName)
        assertEquals(1, h.ready)
        assertFalse(s.current.online)
    }

    @Test fun hostLanRefusesBlankName() {
        val (s, h, _) = newSession("g2")
        assertFalse(s.hostLan())
        assertFalse(s.current.isHost)
        assertEquals(0, h.ready)
    }

    @Test fun guestJoinsReceivesStateAndHostGetsCommands() {
        val (host, guest) = hostAndJoin()
        val (hs, hRec, _) = host
        val (gs, _, gRec) = guest
        assertEquals(listOf("مهمان"), hRec.joins.toList())
        // مهمانِ تازه فوراً عکسِ مخصوص خودش را می‌گیرد
        await { gRec.inbox.firstOrNull() }
        assertEquals("state-for-مهمان", gRec.inbox.first())
        gs.send("play:3")
        await { hRec.commands.firstOrNull() }
        assertEquals("مهمان" to "play:3", hRec.commands.single())
        assertTrue(hs.current.isHost && gs.current.isClient)
    }

    @Test fun pushToAllSendsEachGuestTheirOwnSnapshot() {
        val (host, g1) = hostAndJoin("الف")
        val g2 = newSession("testgame").also {
            it.first.setMyName("ب")
            it.first.joinLan("127.0.0.1", portOf(host.first))
        }
        await { if (g2.first.current.isClient) true else null }
        await { g2.third.inbox.firstOrNull() }
        g1.third.inbox.clear(); g2.third.inbox.clear()
        host.first.pushToAll(listOf("الف", "ب"))
        await { g1.third.inbox.firstOrNull() }
        await { g2.third.inbox.firstOrNull() }
        assertEquals(listOf("state-for-الف"), g1.third.inbox.toList())
        assertEquals(listOf("state-for-ب"), g2.third.inbox.toList())
    }

    @Test fun hostRejectionSurfacesAsConnectError() {
        val host = newSession("testgame", HostRec(acceptError = { "اسم تکراری است" }))
        host.first.setMyName("میزبان")
        host.first.hostLan()
        val guest = newSession("testgame")
        guest.first.setMyName("x")
        guest.first.joinLan("127.0.0.1", portOf(host.first))
        await { guest.first.current.connectError }
        assertEquals("اسم تکراری است", guest.first.current.connectError)
        assertFalse(guest.first.current.isClient)
        assertFalse(guest.first.current.connecting)
    }

    @Test fun guestDisconnectIsReportedToHost() {
        val (host, guest) = hostAndJoin()
        guest.first.leave()
        await { host.second.left.firstOrNull() }
        assertEquals(listOf("مهمان"), host.second.left.toList())
        assertEquals(NetRole.NONE, guest.first.current.role)
    }

    @Test fun hostStopMarksGuestConnectionLost() {
        val (host, guest) = hostAndJoin()
        host.first.leave()
        await { if (guest.first.current.lostConnection) true else null }
        assertTrue(guest.first.current.lostConnection)
    }

    @Test fun leaveResetsStateAndCancelHostingStopsRoom() {
        val (s, _, _) = newSession("g3")
        s.setMyName("علی")
        s.hostLan()
        s.cancelHosting()
        assertEquals(NetRole.NONE, s.current.role)
        assertEquals("", s.current.hostAddress)
        s.leave()
        assertEquals("", s.current.myName)
    }

    @Test fun setOnlineWithoutAccountIsRefused() {
        val (s, _, _) = newSession("g4")
        val err = s.setOnline(true)
        assertNotNull(err)
        assertFalse(s.current.online)
        assertNull(s.setOnline(false))
    }

    @Test fun broadcastReachesAllGuests() {
        val (host, guest) = hostAndJoin()
        await { guest.third.inbox.firstOrNull() }
        host.first.broadcast("hello-all")
        await { guest.third.inbox.firstOrNull { it == "hello-all" } }
    }
}
