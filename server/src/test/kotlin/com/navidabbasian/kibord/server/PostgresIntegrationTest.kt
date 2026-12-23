package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.*
import com.zaxxer.hikari.HikariDataSource
import org.junit.After
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Test

/**
 * تست یکپارچه با Postgres واقعی. فقط وقتی اجرا می‌شود که TEST_DB_URL (و TEST_DB_USER/TEST_DB_PASSWORD) تنظیم شده باشد؛
 * وگرنه رد می‌شود تا CI بدون دیتابیس هم سبز بماند.
 */
class PostgresIntegrationTest {
    private val url = System.getenv("TEST_DB_URL")

    private lateinit var ds: HikariDataSource
    private val schema = "dooz_test_" + UUID.randomUUID().toString().replace("-", "")

    @After fun cleanup() {
        if (!::ds.isInitialized) return
        ds.use { it.connection.use { c -> c.createStatement().use { st ->
            st.execute("drop schema if exists $schema cascade")
        } } }
    }

    private fun repo(): PgUserRepository {
        assumeNotNull(url)
        ds = Db.dataSource(ServerConfig(0, url!!, System.getenv("TEST_DB_USER") ?: "postgres", System.getenv("TEST_DB_PASSWORD") ?: "", "x".repeat(40)))
        ds.connection.use { c -> c.createStatement().use { it.execute("create schema $schema") } }
        ds.close()
        val separator = if ('?' in url) "&" else "?"
        ds = Db.dataSource(ServerConfig(0, "$url${separator}currentSchema=$schema",
            System.getenv("TEST_DB_USER") ?: "postgres", System.getenv("TEST_DB_PASSWORD") ?: "", "x".repeat(40)))
        Db.migrate(ds)
        Db.migrate(ds) // اجرای دوباره باید بی‌اثر باشد
        return PgUserRepository(ds)
    }

    @Test fun createFindAndUniqueness() {
        val r = repo()
        assertTrue(r.ping())
        val u = r.create("ali_1", "علی", "hash", false)
        assertNotNull(u)
        assertNull(r.create("ali_1", "دیگری", "hash2", false)) // یوزرنیم تکراری
        assertEquals("علی", r.findByUsername("ali_1")!!.user.displayName)
        assertEquals("hash", r.findByUsername("ali_1")!!.passwordHash)
        assertEquals("ali_1", r.findById(u!!.id)!!.username)
        assertTrue(r.usernameTaken("ali_1"))
        r.touch(u.id)
    }

    @Test fun databaseRejectsBadUsernameShape() {
        val r = repo()
        try { r.create("BAD NAME", "x", null, true); throw AssertionError("باید خطا می‌داد") } catch (_: java.sql.SQLException) {}
    }

    @Test fun rankedSettlementIsAtomicAndSeasonAndLifetimeAreSeparate() {
        val users = repo()
        val x = users.create("sara", "سارا", "hash", false)!!
        val o = users.create("ali", "علی", "hash", false)!!
        val store = PgDoozStore(ds)
        val win = Outcome("XXXOO....", DoozEnd.LINE, "X")
        repeat(10) { i ->
            val duel = Duel(UUID.randomUUID(), x, o, true, 4052)
            store.start(duel)
            val delta = store.finish(duel, win)
            assertEquals(delta, store.finish(duel, win))
            assertEquals(i + 1, store.score(x.id, 4052).games)
            if (i == 0) {
                assertEquals(20, delta[x.id])
                assertEquals(-20, delta[o.id])
                assertTrue(store.table(x, 4052).rows.isEmpty())
            }
        }
        assertEquals(2, store.table(x, 4052).rows.size)
        assertEquals(1, store.table(x, 4052).mine!!.position)
        assertEquals(2, store.table(o, 0).mine!!.position)
        assertEquals(store.score(x.id, 0).reset(1), store.score(x.id, 4053))
        assertEquals(0, store.table(o, 4053).qualified)
        val practice = Duel(UUID.randomUUID(), x, null, false, 4053)
        store.start(practice)
        assertTrue(store.finish(practice, win).isEmpty())
        assertEquals(10, store.score(x.id, 0).games)
        assertEquals(DoozScore(), store.score(UUID.randomUUID(), 0))
    }

    @Test fun repeatedOpponentsShareHourlyLimitAcrossProtocolsAndRetries() {
        val users = repo()
        val a = users.create("sara","سارا","hash",false)!!
        val b = users.create("ali","علی","hash",false)!!
        val legacy = PgDoozStore(ds)
        val store = ArenaStore(ds)
        val match = Completed(UUID.randomUUID(),GameKind.DOOZ,listOf(a,b),true,season(),listOf(0),emptySet(),"test",today())
        val win = Outcome("XXXOO....",DoozEnd.LINE,"X")
        fun oldMatch(): Map<UUID,Int> {
            val duel = Duel(UUID.randomUUID(),b,a,true,season())
            legacy.start(duel)
            val delta = legacy.finish(duel,win)
            assertEquals(delta,legacy.finish(duel,win))
            return delta
        }
        repeat(5) {
            assertNotNull(store.settle(match.copy(id=UUID.randomUUID()))[a.id]!!.change)
            assertNotNull(oldMatch()[a.id])
        }
        assertTrue(oldMatch().isEmpty())
        repeat(2) { assertNull(store.settle(match)[a.id]!!.change) }
        assertEquals(10,legacy.score(a.id,0).games)
        assertEquals(10,legacy.score(b.id,season()).games)
        assertNotNull(store.settle(match.copy(id=UUID.randomUUID(),kind=GameKind.LUDO))[a.id]!!.change)
        ds.connection.use { it.write("update dooz_matches set finished_at=now()-interval '61 minutes'") }
        assertNotNull(store.settle(match.copy(id=UUID.randomUUID()))[a.id]!!.change)
    }

    @Test fun ledgerMissionsSeasonsShopAndReports() {
        val users = repo()
        val store = ArenaStore(ds)
        val people = List(4) { users.create("user$it","player$it","hash",false)!! }
        val a = people[0]
        val b = people[1]
        val day = today()
        val ranked = Completed(UUID.randomUUID(),GameKind.HOKM,people,true,season(),listOf(0,2),emptySet(),"test",day)
        val paid = store.settle(ranked)
        assertEquals(paid,store.settle(ranked))
        assertEquals(20,paid[a.id]!!.change)
        assertEquals(paid[a.id],paid[people[2].id])
        assertEquals(-20,paid[b.id]!!.change)
        assertEquals(35,store.wallet(a).coins)
        assertEquals(1,store.wallet(a).played)
        repeat(9) { store.settle(ranked.copy(id=UUID.randomUUID())) }
        assertEquals(4,store.ranking(a,Command(Op.RANK,GameKind.HOKM)).table.qualified)
        assertEquals(1,store.ranking(a,Command(Op.RANK,overall=true,lifetime=true)).table.mine!!.position)
        store.awardSeason(a, season())
        assertTrue("🏆" in store.wallet(a).items)
        assertEquals(165+20,store.wallet(a).coins)
        repeat(3) { i ->
            val d = day.plusDays(i.toLong())
            repeat(2) { store.shop(a,Op.DAILY,"",d) }
        }
        assertEquals(295,store.wallet(a).coins)
        repeat(2) { store.shop(a,Op.BUY,"👑") }
        store.shop(a,Op.WEAR,"👑")
        assertEquals("👑",store.wallet(a).wearing)
        assertEquals(95,store.wallet(a).coins)
        repeat(7) {
            store.settle(ranked.copy(id=UUID.randomUUID(),members=listOf(a,null,null,null),ranked=false))
        }
        assertEquals(100,store.wallet(a).coins)
        people.drop(1).forEach { store.community(it,a,Command(Op.REPORT,value=ArenaWire.reasons.first())) }
        assertTrue(store.allowed(a.id))
        ds.connection.use { it.write("update reports set confirmed=true") }
        assertTrue(!store.allowed(a.id))
        store.erase(a)
        assertNull(users.findById(a.id))
        assertNotNull(users.findById(b.id))
    }

    private fun ArenaService.Client.snapshot() = requireNotNull(previous)

    @Test fun inviteWithoutCodeThenChatRejoinAndRejectStaleAction() {
        val users = repo()
        val store = ArenaStore(ds)
        var t = 0L
        val arena = ArenaService(store,users) { t }
        val a = ArenaService.Client(users.create("alex","الف","hash",false)!!)
        val b = ArenaService.Client(users.create("bob","ب","hash",false)!!)
        arena.open(a)
        arena.open(b)
        arena.command(a,Command(Op.FRIEND,target="bob"))
        assertEquals("alex",b.snapshot().contacts.requests.single().username)
        arena.command(b,Command(Op.ACCEPT,target="alex"))
        assertEquals("آنلاین",a.snapshot().contacts.friends.single().status)
        arena.command(a,Command(Op.HOST,GameKind.LUDO))
        arena.command(a,Command(Op.INVITE,target="bob"))
        val invite = b.snapshot().invitations.single()
        arena.command(b,Command(Op.JOIN,value=invite.code))
        val match = a.snapshot().match!!
        assertEquals(GameKind.LUDO,match.game)
        assertEquals(match.id,b.snapshot().match!!.id)
        assertTrue(!match.ranked)
        arena.command(a,Command(Op.QUICK,id=match.id,value=ArenaWire.phrases.first()))
        assertEquals(1,b.snapshot().match!!.chat.size)
        val first = if (match.seat == match.turn) a else b
        val other = if (first === a) b else a
        arena.close(other)
        t += 15_000
        arena.tick()
        assertEquals(45,first.snapshot().match!!.seconds)
        arena.open(ArenaService.Client(other.user))
        val move = Command(Op.PLAY,id=match.id,seq=1,value="roll",target=FairRoll.nonce())
        arena.command(first,move)
        arena.command(first,move)
        assertEquals(1,first.snapshot().match!!.seq)
        assertNotNull(first.snapshot().note)
        arena.command(first,Command(Op.RESIGN,id=match.id))
        assertEquals(0,first.snapshot().match!!.result!!.coins)
    }

    @Test fun matchmakingAndTeamBotFill() {
        val users = repo()
        val store = ArenaStore(ds)
        var t = 0L
        val arena = ArenaService(store,users) { t }
        val people = List(2) { ArenaService.Client(users.create("person$it","p$it","hash",false)!!).also(arena::open) }
        for (kind in listOf(GameKind.HOKM,GameKind.SHELEM)) {
            people.forEach { arena.command(it,Command(Op.QUEUE,kind,ranked=true)) }
            t+=60_000
            arena.tick()
            var n=0
            while (people.first().snapshot().match!!.result==null) {
                check(++n<3500)
                val g = people.first().snapshot().match!!
                assertTrue(!g.ranked)
                assertEquals(2,g.players.count { it.username.isEmpty() })
                val actor = people.firstOrNull { it.snapshot().match!!.seat==g.turn }
                if (actor!=null) {
                    val choice=actor.snapshot().match!!.scene.moves.first()
                    arena.command(actor,Command(Op.PLAY,id=g.id,seq=g.seq+1,value=choice.key))
                } else {
                    t+=1000
                    arena.tick()
                }
            }
            people.forEach {
                val g=it.snapshot().match!!
                assertNull(g.result!!.delta)
                arena.command(it,Command(Op.LEAVE,id=g.id))
            }
        }
        people.forEach { arena.command(it,Command(Op.QUEUE,ranked=true)) }
        val g = people.first().snapshot().match!!
        assertTrue(g.ranked)
        arena.command(people.first(),Command(Op.RESIGN,id=g.id))
        assertEquals(DoozScore(1220,1),PgDoozStore(ds).score(people.last().id,0))
    }

    @Test fun guestProgressTransfersOnceAndGuestTokenCannotFollow() {
        val users=repo()
        val store=ArenaStore(ds)
        val guest=users.create("guest_a","guest",null,true)!!
        store.settle(Completed(UUID.randomUUID(),GameKind.DOOZ,listOf(guest,null),false,season(),
            listOf(0),emptySet(),"test",today()))
        assertEquals(0,store.wallet(guest).coins)
        assertNull(users.register("guest_a","new","hash",guest.id))
        assertEquals(1,store.wallet(guest).played)
        val member=users.register("sara","سارا","hash",guest.id)!!
        assertTrue(member.id!=guest.id)
        assertTrue(users.findById(guest.id)!!.isGuest)
        assertEquals(1,store.wallet(member).played)
        assertEquals(0,store.wallet(guest).played)
    }
}
