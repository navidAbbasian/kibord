package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.*
import com.zaxxer.hikari.HikariDataSource
import org.junit.After
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test fun reissuedRecoveryIsBoundToOneAccountAndClearedOnUse() {
        val users = repo()
        val account = users.create("recover_a", "الف", "before", false)!!
        val other = users.create("recover_b", "ب", "unchanged", false)!!
        val guest = users.create("recover_g", "مهمان", null, true)!!
        val old = ByteArray(32) { 1 }
        val fresh = ByteArray(32) { 2 }
        assertFalse(users.prepareRecovery(guest, fresh))
        assertTrue(users.prepareRecovery(account, old))
        assertTrue(users.prepareRecovery(account, fresh))
        assertNull(users.resetPassword(account.username, old, "unused"))
        assertNull(users.resetPassword(other.username, fresh, "unused"))
        assertEquals("unchanged", users.findByUsername(other.username)?.passwordHash)
        assertEquals(account.id, users.resetPassword(account.username, fresh, "after"))
        assertEquals(account.authVersion+1, users.findById(account.id)?.authVersion)
        assertTrue(ds.tx {
            rows("select recovery_hash is null and recovery_until is null from users where id=?",account.id) {
                it.getBoolean(1)
            }.single()
        })
        assertNull(users.resetPassword(account.username, fresh, "unused"))
    }

    @Test fun recoveryExpiresAndConcurrentUseSucceedsOnce() {
        val users=repo()
        val user=users.create("restoreme","نام","hash",false)!!
        val digest=ByteArray(32){ it.toByte() }
        assertTrue(users.prepareRecovery(user,digest))
        ds.tx { write("update users set recovery_until=now()-interval '1 second' where id=?",user.id) }
        assertNull(users.resetPassword(user.username,digest,"expired"))
        assertTrue(users.prepareRecovery(user,digest))
        val workers=java.util.concurrent.Executors.newFixedThreadPool(2)
        try {
            val results=(1..2).map { workers.submit<UUID?> { users.resetPassword(user.username,digest,"next") } }
            assertEquals(listOf(user.id),results.mapNotNull { it.get() })
            assertFalse(users.prepareRecovery(user,digest))
        } finally { workers.shutdownNow() }
    }

    @Test fun approvalControlsPublication() {
        val user=repo().create("author","آزمایش","hash",false)!!
        val library=ContentLibrary(ds)
        val text="آزمایشگاه نمونه ۵۵۷"
        fun current()=library.file("spy.json")!!
        val initial=current()
        assertEquals("pending",library.submit(user.id,Bank.SPY,listOf(BankItem(text)))?.status)
        assertEquals(initial.first,current().first)
        ds.tx { write("update bank_proposals set status='approved' where author=?",user.id) }
        assertFalse(initial.first==current().first)
        assertFalse(text !in current().second.decodeToString())
        ds.tx { write("update bank_proposals set status='rejected' where author=?",user.id) }
        assertEquals(initial.first,current().first)
    }

    @Test fun browserAndNativeShareEveryPartyTable() {
        val users=repo()
        val arena=ArenaService(ArenaStore(ds),users)
        val group=List(5) { i ->
            val user=users.create("seat$i","نفر $i","hash",false)!!
            ArenaService.Client(user,web=i==0,webPartyEnabled=i==0).also(arena::open)
        }
        val browser=group.first()
        for (kind in GameKind.entries.filter { it.party }) {
            val players=group.take(kind.defaultSeats)
            val host=if(kind==GameKind.MAFIA || kind==GameKind.NAMES) browser else players.last()
            arena.command(host,Command(Op.HOST,kind,players.size))
            val join=Command(Op.JOIN,value=host.snapshot().queue!!.room)
            players.filterNot { it===host }.forEach { arena.command(it,join) }
            val views=players.map { it.snapshot().match!! }
            assertEquals(1,views.map { it.id }.distinct().size)
            assertFalse(views.first().ranked)
            val actor=views.indexOfFirst { it.seat==it.turn }
            val view=views[actor]
            assertTrue(views.filter { it.seat!=it.turn }.all { it.scene.moves.isEmpty() && it.scene.inputs.isEmpty() })
            val move=view.scene.moves.first().key
            arena.command(players[actor],Command(Op.PLAY,id=view.id,seq=view.seq+1,value=move,
                target=when(move) { "submit" -> "|||||"; "clue" -> "بزرگ"; else -> "" }))
            assertTrue(players.all { it.snapshot().match!!.seq==view.seq+1 })
            arena.command(browser,Command(Op.RESIGN,id=view.id))
            players.forEach { arena.command(it,Command(Op.LEAVE,id=view.id)) }
        }
    }

    @Test fun delayedSocketCannotEvictFreshConnectionOrPauseItsSeat() {
        val users=repo()
        val arena=ArenaService(ArenaStore(ds),users)
        val phone=UUID.randomUUID()
        val owner=users.create("owner","میزبان","hash",false)!!
        fun socket(n:Long)=ArenaService.Client(owner,processId=phone,generation=n)
        val host=socket(1).also(arena::open)
        val guest=ArenaService.Client(users.create("pal","مهمان","hash",false)!!).also(arena::open)
        arena.command(host,Command(Op.HOST,GameKind.HAFT,2))
        arena.command(guest,Command(Op.JOIN,value=host.snapshot().queue!!.room))
        val prior=host.snapshot().match!!
        val fresh=socket(3).also(arena::open)
        arena.close(host)
        val late=socket(2).also(arena::open)
        assertTrue(late.out.tryReceive().getOrThrow().terminal)
        arena.close(late)
        arena.command(fresh,Command(Op.QUICK,id=prior.id,value=ArenaWire.phrases.first()))
        assertEquals(1,guest.snapshot().match!!.chat.size)
        assertEquals(prior.id,fresh.snapshot().match!!.id)
        assertEquals(prior.seat,fresh.snapshot().match!!.seat)
        assertNull(guest.snapshot().match!!.paused)
    }

    @Test fun invitedPlayerCanTakeBackTheSameSeatAfterBotCover() {
        val users=repo()
        var t=0L
        val arena=ArenaService(ArenaStore(ds),users){t}
        val group=List(3){ ArenaService.Client(users.create("room$it","p$it","hash",false)!!).also(arena::open) }
        val host=group.first()
        val guest=group[1]
        arena.command(host,Command(Op.FRIEND,target="room1"))
        arena.command(guest,Command(Op.ACCEPT,target="room0"))
        arena.command(host,Command(Op.HOST,GameKind.JARIME,3))
        arena.command(host,Command(Op.INVITE,target="room1"))
        val invite=guest.snapshot().invitations.single()
        group.drop(1).forEach { arena.command(it,Command(Op.JOIN,value=invite.code)) }
        val before=guest.snapshot().match!!
        arena.close(guest)
        assertEquals("p1",host.snapshot().match!!.paused)
        t+=60_001
        arena.tick()
        val covered=host.snapshot().match!!
        assertNull(covered.paused)
        assertEquals("",covered.players[before.seat].username)
        val back=ArenaService.Client(guest.user).also(arena::open)
        val restored=back.snapshot().match!!
        assertEquals(before.id,restored.id)
        assertEquals(before.seat,restored.seat)
        assertEquals("room1",restored.players[before.seat].username)
        assertEquals(restored.players,host.snapshot().match!!.players)
        val live=listOf(host,back,group[2])
        repeat(3) {
            val actor=live.single { it.snapshot().match!!.let { m -> m.seat==m.turn } }
            repeat(2) {
                t+=3500
                arena.tick()
                val m=actor.snapshot().match!!
                val key=m.scene.moves.first().key
                arena.command(actor,Command(Op.PLAY,id=m.id,seq=m.seq+1,value=key))
                assertEquals(m.seq+1,actor.snapshot().match!!.seq)
            }
        }
        assertEquals(6,back.snapshot().match!!.seq)
    }

    @Test fun fineTableWaitsForHumansAndCountsVotesBySocketSeat() {
        val users=repo()
        var t=0L
        val arena=ArenaService(ArenaStore(ds),users){t}
        val clients=List(4) { ArenaService.Client(users.create("fine$it","f$it","hash",false)!!).also(arena::open) }
        val host=clients.first()
        arena.command(host,Command(Op.HOST,GameKind.JARIME,4))
        val code=host.snapshot().queue!!.room
        clients.drop(1).forEach { arena.command(it,Command(Op.JOIN,value=code)) }
        val seats=clients.sortedBy { it.snapshot().match!!.seat }
        fun state()=host.snapshot().match!!
        fun send(i:Int,key:String) {
            val m=state()
            arena.command(seats[i],Command(Op.PLAY,id=m.id,seq=m.seq+1,value=key))
        }
        fun waitFor(ms:Long) { t+=ms; arena.tick() }
        waitFor(100_000)
        assertEquals(0,state().seq)
        send(0,"draw")
        send(0,"1")
        assertEquals(1,state().seq)
        waitFor(1600)
        send(0,"0")
        assertEquals(0,state().turn)
        waitFor(3100)
        assertEquals(1,state().turn)
        seats.forEachIndexed { index,client ->
            val moves=client.snapshot().match!!.scene.moves.map { it.key }
            assertEquals(if(index==1) listOf("draw") else emptyList<String>(),moves)
        }
        send(2,"fine:0")
        send(1,"yes:0")
        send(1,"yes:0")
        assertEquals(listOf(1),state().scene.fineTable!!.ballot!!.yes)
        send(3,"yes:0")
        assertEquals(1,state().scene.fineTable!!.penalties[0])
        waitFor(3000)
        send(1,"draw")
        waitFor(1500)
        send(1,"0")
        waitFor(1100)
        send(2,"fine:1")
        assertNotNull(state().scene.fineTable!!.ballot)
        waitFor(26_000)
        assertNull(state().scene.fineTable!!.ballot)
        assertEquals(1,state().scene.fineTable!!.penalties.sum())
        waitFor(1500)
        assertEquals(1,state().turn)
        seats.forEachIndexed { index,client ->
            val moves=client.snapshot().match!!.scene.moves.map { it.key }
            assertEquals(if(index==1) listOf("draw") else emptyList<String>(),moves)
        }
    }

    @Test fun newTablesAcceptFullRoomsAndProtectLegacyClients() {
        val users=repo()
        val accounts=List(10) { users.create("desk$it","بازیکن $it","hash",false)!! }
        for(kind in listOf(GameKind.HAFT,GameKind.JARIME)) {
            val arena=ArenaService(ArenaStore(ds),users)
            val group=accounts.take(kind.seats.last).map { ArenaService.Client(it).also(arena::open) }
            val host=group.first()
            arena.command(host,Command(Op.HOST,kind,group.size))
            val code=host.snapshot().queue!!.room
            group.drop(1).forEach { arena.command(it,Command(Op.JOIN,value=code)) }
            val matches=group.map { ArenaWire.state(ArenaWire.encode(it.snapshot())).match!! }
            assertEquals(1,matches.map { it.id }.distinct().size)
            assertEquals(1,matches.count { it.scene.moves.isNotEmpty() })
            if(kind==GameKind.HAFT) assertEquals(42,matches.flatMap { it.scene.seven!!.hand }.toSet().size)
            else assertTrue(matches.all { it.scene.fineTable!!.center.size==12 })
        }
        val arena=ArenaService(ArenaStore(ds),users)
        val user=accounts.first()
        val modern=ArenaService.Client(user).also(arena::open)
        arena.command(modern,Command(Op.QUEUE,GameKind.HAFT))
        val legacy=ArenaService.Client(user,modernCards=false).also(arena::open)
        assertNull(legacy.snapshot().queue)
        assertFalse(legacy.supports(GameKind.UNO,4,GameVariant.RELAY,0))
        assertTrue(legacy.supports(GameKind.UNO,4,GameVariant.DEFAULT,0))
    }

    @Test fun privateTeamsWaitForHostAndKeepPartnersOpposite() {
        val users = repo()
        val accounts = List(4) { users.create("team$it","بازیکن $it","hash",false)!! }
        for (game in listOf(GameKind.HOKM,GameKind.SHELEM,GameKind.KHAJ,GameKind.UNO)) {
            val arena = ArenaService(ArenaStore(ds),users)
            val group = accounts.map { ArenaService.Client(it).also(arena::open) }
            val host = group.first()
            fun queue() = host.snapshot().queue!!
            arena.command(host,Command(Op.HOST,game,4,value="teams",variant=if(game==GameKind.UNO) GameVariant.RELAY else GameVariant.DEFAULT))
            val join = Command(Op.JOIN,value=queue().room)
            group.drop(1).forEach { arena.command(it,join) }
            assertEquals(4,queue().ready)
            val token = queue().teamToken
            assertTrue(token.isNotBlank())
            arena.command(group[1],Command(Op.PARTNER,id=token,seq=3))
            assertEquals(1,queue().partner)
            arena.command(host,Command(Op.PARTNER,id=token,seq=3))
            assertTrue(group.all { it.snapshot().queue!!.partner==3 })
            arena.command(host,Command(Op.FILL,id=token))
            assertNull(host.snapshot().match)
            arena.command(group[3],Command(Op.CANCEL))
            assertEquals(-1,queue().partner)
            if (game!=GameKind.SHELEM) arena.command(group[3],join)
            arena.command(host,Command(Op.FILL,id=queue().teamToken))
            val match=host.snapshot().match!!
            assertEquals(0,match.seat)
            assertEquals(if (game==GameKind.SHELEM) "" else "team3",match.players[2].username)
            assertEquals(1,group[1].snapshot().match!!.seat)
            assertEquals(3,group[2].snapshot().match!!.seat)
        }
    }

    @Test fun avatarFollowsAccountAcrossContactsInviteRoomAndMatch() {
        val users = repo()
        val arena = ArenaService(ArenaStore(ds),users)
        val a = ArenaService.Client(users.create("sara","سارا","hash",false)!!)
        val b = ArenaService.Client(users.create("ali","علی","hash",false)!!)
        arena.open(a)
        arena.open(b)
        arena.command(a,Command(Op.FRIEND,target="ali"))
        arena.command(b,Command(Op.ACCEPT,target="sara"))
        arena.setAvatar(a.id,"panda",null)
        assertEquals("panda",users.findByUsername("sara")!!.user.avatar)
        assertEquals("panda",b.snapshot().contacts.friends.single().avatar)
        arena.command(a,Command(Op.HOST,GameKind.DOOZ))
        arena.command(a,Command(Op.INVITE,target="ali"))
        assertEquals(listOf("panda"),a.snapshot().queue!!.avatars)
        val key=UUID.randomUUID().toString()
        arena.setAvatar(a.id,key,byteArrayOf(1,2,3))
        val invite=b.snapshot().invitations.single()
        assertEquals(key,invite.avatar)
        arena.command(b,Command(Op.JOIN,value=invite.code))
        fun sara()=b.snapshot().match!!.players.first { it.username=="sara" }
        assertEquals(key,sara().avatar)
        assertEquals(key,users.findById(a.id)!!.avatar)
        arena.setAvatar(a.id,"fox",null)
        assertEquals("fox",sara().avatar)
        assertNull(users.photo(key))
        assertEquals("fox",ArenaStore(ds).ranking(a.user,Command(Op.RANK)).table.mine!!.avatar)
    }

    @Test fun guestPortraitMovesOnlyOnceAndIsRemovedWithTheAccount() {
        val users=repo()
        val guest=users.create("guest_az","الف",null,true)!!
        val key=UUID.randomUUID().toString()
        users.changeAvatar(guest.id,key,byteArrayOf(4,5,6))
        val registered=users.register("sara","سارا","hash",guest.id)!!
        assertEquals(key,registered.avatar)
        assertEquals("",users.findById(guest.id)!!.avatar)
        assertEquals(key,users.findById(registered.id)!!.avatar)
        assertTrue(users.photo(key)!!.contentEquals(byteArrayOf(4,5,6)))
        ArenaStore(ds).erase(registered)
        assertNull(users.photo(key))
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

    @Test fun privateBanksAreIsolatedAndRejectStaleWrites() {
        val users=repo()
        val a=users.create("alpha","alpha","hash",false)!!
        val b=users.create("beta","beta","hash",false)!!
        val library=ContentLibrary(ds)
        val bank=Bank.KALAMZ
        val read=PersonalBank(bank.game,0)
        val update=read.copy(items=listOf(BankItem("باران")))
        assertEquals(1,library.sync(a.id,bank,update)?.revision)
        assertNull(library.sync(a.id,bank,update))
        assertEquals(emptyList<BankItem>(),library.sync(b.id,bank,read)?.items)
        assertEquals(update.items,library.sync(a.id,bank,read)?.items)
        assertEquals(2,library.sync(a.id,bank,update.copy(revision=1,items=emptyList()))?.revision)
        val sun=BankItem("خورشید")
        val cloud=BankItem("ابر")
        library.sync(a.id,bank,read.copy(revision=2,items=listOf(sun)))
        val merged=library.sync(a.id,bank,read.copy(revision=2,base=emptyList(),items=listOf(cloud)))
        assertEquals(setOf(sun,cloud),merged!!.items!!.toSet())
        assertNull(library.sync(a.id,bank,read.copy(revision=2,base=emptyList(),items=listOf(sun.copy(level=1)))))
        assertEquals(merged,library.sync(a.id,bank,read))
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
        assertEquals(15,store.wallet(a).xp)
        assertEquals(1,store.wallet(a).weeklyWins)
        assertEquals(1,store.wallet(a).weeklyPlayed)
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
        assertEquals("👑",store.wallet(a).wearing)
        store.shop(a,Op.WEAR,"")
        store.shop(a,Op.BUY,"👑") // duplicate delivery must not undo removal
        assertEquals("",store.wallet(a).wearing)
        store.shop(a,Op.WEAR,"👑")
        assertEquals("👑",store.wallet(a).wearing)
        assertEquals(95,store.wallet(a).coins)
        repeat(7) {
            store.settle(ranked.copy(id=UUID.randomUUID(),members=listOf(a,null,null,null),ranked=false))
        }
        assertEquals(100,store.wallet(a).coins)
        store.shop(a,Op.BUY,"backRuby")
        assertEquals("backRuby",store.wallet(a).back)
        assertEquals("👑",store.wallet(a).wearing)
        assertTrue(runCatching { store.shop(a,Op.WEAR,"backIris") }.isFailure)
        assertTrue(runCatching { store.shop(a,Op.BUY,"feltRuby") }.isFailure)
        assertEquals("backRuby",store.wallet(a).back)
        assertEquals(60,store.wallet(a).coins)
        store.shop(a,Op.WEAR,"back")
        assertEquals("",store.wallet(a).back)
        assertEquals("👑",store.wallet(a).wearing)
        people.drop(1).forEach { store.community(it,a,Command(Op.REPORT,value=ArenaWire.reasons.first())) }
        assertTrue(store.allowed(a.id))
        ds.connection.use { it.write("update reports set confirmed=true") }
        assertTrue(!store.allowed(a.id))
        store.erase(a)
        assertNull(users.findById(a.id))
        assertNotNull(users.findById(b.id))
    }

    private fun ArenaService.Client.snapshot() = requireNotNull(previous)

    @Test fun rolloutProbePreservesExistingPartialAllocation() {
        repo()
        ds.tx { write("update feature_rollout set percent=37 where feature='shop'") }
        val original = ds.tx { readRollout() }
        assertEquals("off-on-restored",verifyRollout(ds))
        assertEquals(original,ds.tx { readRollout() })
    }

    @Test fun shopRolloutCanStopAndResumeWithoutRestartOrLostCoins() {
        val users = repo()
        val store = ArenaStore(ds)
        var time = 0L
        val arena = ArenaService(store, users) { time }
        val host = ArenaService.Client(users.create("toggle", "toggle", "hash", false)!!)
        repeat(3) { store.shop(host.user, Op.DAILY, "", today().minusDays(2L-it)) }
        arena.open(host)
        val before = store.wallet(host.user).coins
        fun toggle(percent: Int) {
            ds.tx { write("update feature_rollout set percent=? where feature='shop'",percent) }
            time += 16000
            arena.tick()
            arena.command(host, Command(Op.BUY, value="🌿"))
        }
        toggle(0)
        assertEquals(before, store.wallet(host.user).coins)
        assertEquals("", store.wallet(host.user).wearing)
        toggle(100)
        assertEquals(before-25, store.wallet(host.user).coins)
        assertEquals("🌿", store.wallet(host.user).wearing)
    }

    @Test fun equippedSkinsReachEveryPlayerAndSurviveReconnect() {
        val users=repo()
        val store=ArenaStore(ds)
        val arena=ArenaService(store,users) { 0L }
        val host=ArenaService.Client(users.create("host","host","hash",false)!!)
        val friend=ArenaService.Client(users.create("friend","friend","hash",false)!!)
        repeat(21) { store.shop(host.user,Op.DAILY,"",today().minusDays(20L-it)) }
        arena.open(host)
        arena.open(friend)
        for(item in listOf("feltRuby","backIris","🌿","trimIce","clapFire","decoStar","rareNova","winxGold")) arena.command(host,Command(Op.BUY,value=item))
        val mine=store.ranking(host.user,Command(Op.RANK,GameKind.UNO))
        assertEquals("🌿host",mine.table.mine?.name)
        assertEquals("rareNova",mine.table.mine?.avatar)
        arena.command(host,Command(Op.HOST,GameKind.UNO,2))
        val room=host.snapshot().queue!!.room
        arena.command(friend,Command(Op.JOIN,value=room))
        fun checkOwner(client:ArenaService.Client) {
            val owner=client.snapshot().match!!.players.single { it.username=="host" }
            assertEquals("feltRuby",owner.felt)
            assertEquals("backIris",owner.back)
            assertEquals("trimIce",owner.trim)
            assertEquals("rareNova",owner.avatar)
            assertEquals("winxGold",owner.winx)
            assertEquals("🌿",owner.frame)
        }
        checkOwner(host)
        checkOwner(friend)
        arena.close(friend)
        val back=ArenaService.Client(friend.user)
        arena.open(back)
        checkOwner(back)
        val match=requireNotNull(host.previous?.match)
        arena.command(host,Command(Op.RESIGN,id=match.id))
        val proposed=Command(Op.REMATCH,id=match.id,value="DOOZ-1")
        arena.command(host,proposed)
        assertEquals("DOOZ-1",back.snapshot().match!!.result!!.proposal)
        arena.command(back,proposed)
        assertEquals(GameKind.DOOZ,host.snapshot().match!!.game)
    }

    @Test fun observersNeedUnanimousConsentAndReceiveNoSeat() {
        val users=repo()
        val arena=ArenaService(ArenaStore(ds),users){1000L}
        val (a,b,visitor)=List(3){ ArenaService.Client(users.create("watch$it","watch$it","hash",false)!!) }
        listOf(a,b,visitor).forEach(arena::open)
        arena.command(a,Command(Op.FRIEND,target="watch2"))
        arena.command(visitor,Command(Op.ACCEPT,target="watch0"))
        arena.command(a,Command(Op.HOST,turnSeconds=45))
        val room=a.snapshot().queue!!
        assertEquals(29,room.qr.size)
        arena.command(b,Command(Op.JOIN,value=room.room))
        val game=a.snapshot().match!!
        assertEquals(45,game.seconds)
        val toggle=Command(Op.CONTROL,id=game.id,value="spectate")
        arena.command(a,toggle)
        arena.command(visitor,Command(Op.WATCH,target="watch0"))
        assertTrue(visitor.snapshot().watching.isEmpty())
        arena.command(b,toggle)
        arena.command(visitor,Command(Op.WATCH,target="watch0"))
        val view=visitor.snapshot()
        assertTrue(view.watching.isNotEmpty())
        assertNull(view.match)
        arena.command(b,toggle)
        assertTrue(visitor.snapshot().watching.isEmpty())
        arena.command(a,Command(Op.PRIVACY,value="hide"))
        assertEquals("آفلاین",visitor.snapshot().contacts.friends.single().status)
    }

    @Test fun manyTablesRestartAndSettleOnce() {
        val users=repo()
        val store=ArenaStore(ds)
        val arena=ArenaService(store,users){0L}
        val tables=List(16) { i ->
            List(2){j->ArenaService.Client(users.create("load${i}_$j","test","hash",false)!!)}
        }
        tables.flatten().forEach(arena::open)
        val workers=java.util.concurrent.Executors.newFixedThreadPool(4)
        try {
            tables.map { players->workers.submit {
                val (a,b)=players
                arena.command(a,Command(Op.HOST,GameKind.UNO,2))
                arena.command(b,Command(Op.JOIN,value=a.snapshot().queue!!.room))
            }}.forEach { it.get() }
        }finally{workers.shutdownNow()}
        val before=tables.flatten().associate { it.id to it.snapshot().match!! }
        assertEquals(16,before.values.map { it.id }.distinct().size)
        val next=ArenaService(store,users){100000L}
        next.restore()
        for(pair in tables){
            val peers=pair.map { ArenaService.Client(it.user) }
            peers.forEach(next::open)
            peers.forEach { p->
                val expected=before.getValue(p.id)
                val view=p.snapshot().match!!
                assertEquals(expected.id,view.id)
                assertEquals(expected.scene,view.scene)
            }
            val a=peers.first()
            val resign=Command(Op.RESIGN,id=a.snapshot().match!!.id)
            next.command(a,resign)
            next.command(a,resign)
        }
        next.shutdown()
        assertEquals(16,ds.tx {rows("select count(*) from arena_matches"){it.getInt(1)}.single()})
        assertEquals(0,ds.tx {rows("select count(*) from live_arena"){it.getInt(1)}.single()})
    }

    @Test fun staleWriterCannotCheckpointOrAward() {
        repo()
        val epoch=java.util.UUID.randomUUID()
        ds.tx { write("insert into arena_epoch(id) values(?)",epoch) }
        val store=ArenaStore(ds,epoch)
        store.authoritative { write("update arena_epoch set id=?",java.util.UUID.randomUUID()) }
        val error=runCatching { store.authoritative { error("stale writer reached mutation") } }.exceptionOrNull()
        assertTrue(error is java.sql.SQLException)
    }

    @Test fun cupOnlyAdvancesFromItsVerifiedMatches() {
        val users=repo()
        val store=ArenaStore(ds)
        val arena=ArenaService(store,users){1000L}
        val all=List(4) { ArenaService.Client(users.create("cup$it","cup$it","hash",false)!!) }
        all.forEach(arena::open)
        val host=all.first()
        all.drop(1).forEach {
            arena.command(host,Command(Op.FRIEND,target=it.user.username))
            arena.command(it,Command(Op.ACCEPT,target=host.user.username))
            arena.command(host,Command(Op.GROUP,target=it.user.username,value="add"))
            arena.command(it,Command(Op.CUP,value="accept"))
        }
        arena.command(host,Command(Op.CUP,value="DOOZ"))
        val first=requireNotNull(store.cup(host.id))
        fun playRound(cup:Cup) {
            for(pair in cup.current.chunked(2)){
                val (a,b)=pair.map { name->all.single { it.user.username==name } }
                arena.command(a,Command(Op.CUP,value="ready"))
                arena.command(b,Command(Op.CUP,value="ready"))
                val id=a.snapshot().match!!.id
                arena.command(a,Command(Op.RESIGN,id=id))
                listOf(a,b).forEach { arena.command(it,Command(Op.LEAVE,id=id)) }
                assertEquals(cup.id,store.cup(b.id)!!.id)
            }
        }
        playRound(first)
        val final=store.cup(host.id)!!
        assertEquals(2,final.current.size)
        playRound(final)
        val champion=store.cup(host.id)!!
        assertTrue(champion.done)
        assertEquals(first.current.last(),champion.current.single())
        all.forEach { assertEquals(champion,store.cup(it.id)) }
    }

    @Test fun backgammonClockRunsOnlyForMoverAndSurvivesSwitchingTables() {
        val users=repo()
        var t=0L
        val arena=ArenaService(ArenaStore(ds),users){t}
        val seats=List(3){ ArenaService.Client(users.create("clock$it","c$it","hash",false)!!).also(arena::open) }
        val a=seats[0]
        fun join(b:ArenaService.Client, seconds:Int=180){
            arena.command(a,Command(Op.HOST,GameKind.BACKGAMMON,turnSeconds=seconds))
            arena.command(b,Command(Op.JOIN,value=a.snapshot().queue!!.room))
        }
        join(seats[1])
        val first=a.snapshot().match!!
        assertEquals(listOf(180,180),first.clocks)
        t+=12000
        arena.command(a,Command(Op.CONTROL,id=first.id,value="minimize"))
        assertTrue(first.id in a.snapshot().openGames)
        join(seats[2],120)
        val second=a.snapshot().match!!
        assertTrue(first.id!=second.id)
        assertEquals(listOf(120,120),second.clocks)
        t+=3000
        arena.command(a,Command(Op.CONTROL,id=first.id,value="reopen"))
        val now=a.snapshot()
        assertTrue(second.id in now.openGames)
        assertEquals(first.id,now.match!!.id)
        assertEquals(listOf(165,180),now.match!!.clocks)
        t+=165000
        arena.tick()
        val end=a.snapshot().match!!
        assertEquals(listOf(1),end.result!!.winners)
        assertEquals(0,end.seq)
    }

    @Test fun restartRestoresRoomThenRestoresTheSameMatch() {
        val users=repo()
        var t=0L
        fun service()=ArenaService(ArenaStore(ds),users){t}
        val host=users.create("host","host","hash",false)!!
        val peer=users.create("peer","peer","hash",false)!!
        val first=service()
        val h=ArenaService.Client(host)
        first.open(h)
        first.command(h,Command(Op.HOST))
        val room=h.snapshot().queue!!.room
        first.shutdown()
        t=500000
        val second=service()
        second.restore()
        val a=ArenaService.Client(host)
        val b=ArenaService.Client(peer)
        second.open(a)
        assertEquals(room,a.snapshot().queue!!.room)
        second.open(b)
        second.command(b,Command(Op.JOIN,value=room))
        val before=a.snapshot().match!!
        second.command(a,Command(Op.CONTROL,id=before.id,value="pause"))
        assertTrue("yes" in b.snapshot().match!!.controls)
        second.command(b,Command(Op.CONTROL,id=before.id,value="yes"))
        assertTrue(a.snapshot().match!!.holding)
        t+=42000
        second.command(a,Command(Op.CONTROL,id=before.id,value="resume"))
        assertEquals(before.seconds,a.snapshot().match!!.seconds)
        second.command(a,Command(Op.CONTROL,id=before.id,value="cover"))
        second.command(b,Command(Op.CONTROL,id=before.id,value="yes"))
        assertTrue("return" in a.snapshot().match!!.controls)
        second.command(a,Command(Op.CONTROL,id=before.id,value="return"))
        second.shutdown()
        t+=700000
        val third=service()
        third.restore()
        val c=ArenaService.Client(host)
        third.open(c)
        assertNotNull(c.snapshot().match!!.paused)
        third.open(ArenaService.Client(peer))
        val after=c.snapshot().match!!
        assertEquals(before.id,after.id)
        assertEquals(before.scene,after.scene)
        assertEquals(before.seconds,after.seconds)
        assertEquals(null,after.paused)
    }

    @Test fun onlyExplicitlyListedRoomsAreDiscoverableAndBlocksApply() {
        val users=repo()
        val arena=ArenaService(ArenaStore(ds),users) { 0L }
        val host=ArenaService.Client(users.create("host","host","hash",false)!!)
        val friend=ArenaService.Client(users.create("friend","friend","hash",false)!!)
        val other=ArenaService.Client(users.create("other","other","hash",false)!!)
        listOf(host,friend,other).forEach(arena::open)
        fun rooms(c:ArenaService.Client):List<Invite>{
            arena.command(c,Command(Op.OPEN))
            return c.snapshot().publicTables
        }
        arena.command(host,Command(Op.HOST))
        assertTrue(rooms(friend).isEmpty())
        arena.command(host,Command(Op.CANCEL))
        arena.command(host,Command(Op.BLOCK,target="other"))
        arena.command(host,Command(Op.HOST,listed=true))
        val code=rooms(friend).single().code
        assertTrue(rooms(other).isEmpty())
        arena.command(friend,Command(Op.JOIN,value=code))
        assertNotNull(host.snapshot().match)
        assertEquals("1",arena.activity()["activeTables"])
        assertEquals("2",arena.activity()["playingUsers"])
        assertEquals("0",arena.activity()["waitingUsers"])
        assertTrue(rooms(other).isEmpty())
    }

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
        arena.command(a,Command(Op.GROUP,target="bob",value="add"))
        assertTrue(a.snapshot().contacts.friends.single().grouped)
        assertFalse(b.snapshot().contacts.friends.single().grouped)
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

    @Test fun threeTimeoutsCancelWithoutPayingAnyoneAndManualPlayRestoresTheBudget() {
        val users = repo()
        val store = ArenaStore(ds)
        var t = 0L
        val arena = ArenaService(store,users) { t }
        val seats = List(2) { ArenaService.Client(users.create("player$it","p$it","hash",false)!!).also(arena::open) }
        fun queue() {
            seats.forEach { arena.command(it,Command(Op.QUEUE,ranked=true)) }
        }
        fun active() = seats.first { it.snapshot().match!!.run { turn==seat } }
        fun waitTurn(ms:Long) { t += ms; arena.tick() }
        fun play() {
            val client = active()
            val m = client.snapshot().match!!
            arena.command(client,Command(Op.PLAY,id=m.id,seq=m.seq+1,value=m.scene.moves.first().key))
        }
        queue()
        val first = active()
        waitTurn(30_000)
        assertEquals(1,first.snapshot().match!!.seq)
        play()
        assertEquals(20,first.snapshot().match!!.seconds)
        play()
        play()
        assertEquals(30,first.snapshot().match!!.seconds)
        arena.command(first,Command(Op.RESIGN,id=first.snapshot().match!!.id))
        seats.forEach { arena.command(it,Command(Op.LEAVE,id=it.snapshot().match!!.id)) }
        queue()
        val absent = active()
        val other = seats.first { it != absent }
        val db = PgDoozStore(ds)
        val before = seats.associateWith { db.score(it.id,0) }
        waitTurn(30_000)
        waitTurn(30_000)
        assertEquals(20,absent.snapshot().match!!.seconds)
        waitTurn(20_000)
        waitTurn(20_000)
        assertEquals(2,absent.snapshot().match!!.missed)
        waitTurn(19_999)
        assertNull(absent.snapshot().match!!.result)
        waitTurn(1)
        seats.forEach {
            val r = it.snapshot().match!!.result!!
            assertEquals(absent.snapshot().match!!.seat,r.inactive)
            assertTrue(r.winners.isEmpty())
            assertEquals(0,r.coins)
            assertEquals(if (it == absent) -20 else 0,r.delta)
        }
        assertEquals(before.getValue(other),db.score(other.id,0))
        assertEquals(before.getValue(absent).elo - 20,db.score(absent.id,0).elo)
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
                if (g.breakMillis > 0) {
                    t += g.breakMillis
                    arena.tick()
                } else if (actor!=null) {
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

    @Test fun queuesInvitesReplayAndLegacyClientsRespectVariantsAndGoals() {
        val users = repo()
        val arena = ArenaService(ArenaStore(ds),users)
        val a = ArenaService.Client(users.create("alex","الف","hash",false)!!)
        val b = ArenaService.Client(users.create("bob","ب","hash",false)!!)
        val old = ArenaService.Client(users.create("old","قدیمی","hash",false)!!,variantsEnabled=false)
        listOf(a,b,old).forEach(arena::open)
        val earlier=ArenaService.Client(users.create("prev","قبلی","hash",false)!!,extraUno=false)
        assertFalse(earlier.supports(GameKind.UNO,2,GameVariant.DRAW_UNTIL,200))
        assertTrue(earlier.supports(GameKind.UNO,2,GameVariant.MERCILESS,200))
        val queue = Command(Op.QUEUE, GameKind.UNO, variant=GameVariant.MERCILESS, goal=200)
        arena.command(old,queue)
        assertNull(old.snapshot().queue)
        arena.command(a,queue.copy(goal=99))
        assertNull(a.snapshot().queue)
        arena.command(a,queue.copy(variant=GameVariant.DUTCH))
        assertNull(a.snapshot().queue)
        arena.command(a,queue)
        for (different in listOf(queue.copy(variant=GameVariant.SEVEN_ZERO),queue.copy(goal=0))) {
            arena.command(b,different)
            arena.tick()
            assertEquals(1,a.snapshot().queue!!.ready)
            assertEquals(1,b.snapshot().queue!!.ready)
            arena.command(b,Command(Op.CANCEL))
        }
        arena.command(b,queue)
        val first=a.snapshot().match!!
        assertEquals(200,first.goal)
        assertEquals(GameVariant.MERCILESS,first.variant)
        arena.command(a,Command(Op.RESIGN,id=first.id))
        listOf(a,b).forEach { arena.command(it,Command(Op.AGAIN,id=first.id)) }
        val replay=b.snapshot().match!!
        assertTrue(replay.id!=first.id)
        assertEquals(first.variant,replay.variant)
        assertEquals(first.goal,replay.goal)
        arena.command(a,Command(Op.RESIGN,id=replay.id))
        listOf(a,b).forEach { arena.command(it,Command(Op.LEAVE,id=replay.id)) }
        arena.command(a,Command(Op.FRIEND,target="bob"))
        arena.command(b,Command(Op.ACCEPT,target="alex"))
        arena.command(a,Command(Op.HOST,GameKind.BACKGAMMON,variant=GameVariant.HYPER,goal=5))
        arena.command(a,Command(Op.INVITE,target="bob"))
        val inv=b.snapshot().invitations.single()
        assertEquals(GameVariant.HYPER,inv.variant)
        assertEquals(5,inv.goal)
        arena.command(old,Command(Op.JOIN,value=inv.code))
        assertNull(old.snapshot().match)
        arena.command(b,Command(Op.JOIN,value=inv.code))
        val match=b.snapshot().match!!
        assertEquals(3,match.scene.bg!!.rules.piecesPerPlayer)
        assertEquals(5,match.scene.cube!!.length)
        arena.close(b)
        val rejoined=ArenaService.Client(b.user)
        arena.open(rejoined)
        assertEquals(match.variant,rejoined.snapshot().match!!.variant)
        assertEquals(5,rejoined.snapshot().match!!.goal)
    }

    @Test fun khajScoringStopsBothClocksAndSurvivesReconnection() {
        val users=repo()
        var t=0L
        val arena=ArenaService(ArenaStore(ds),users) { t }
        val clients=List(2) { ArenaService.Client(users.create("player$it","p$it","hash",false)!!).also(arena::open) }
        clients.forEach { arena.command(it,Command(Op.QUEUE,GameKind.KHAJ)) }
        repeat(48) {
            val current=clients.first { it.snapshot().match!!.run { turn==seat } }
            val view=current.snapshot().match!!
            val card=view.scene.cards.first()
            val take=com.navidabbasian.kibord.games.khaj.KhajRules.choices(card,view.scene.khaj!!.table).first()
            arena.command(current,Command(Op.PLAY,id=view.id,seq=view.seq+1,value=card.id,
                target=take.joinToString(","){ c->c.id }))
            if(it<47) { t+=4000; arena.tick() }
        }
        val a=clients.first()
        val b=clients.last()
        val last=a.snapshot().match!!
        assertEquals(22300,last.breakMillis)
        assertEquals("آخرین برگ",last.scene.transition)
        assertTrue(last.scene.cards.isEmpty())
        assertEquals(last.scene,b.snapshot().match!!.scene)
        t+=2300
        arena.tick()
        val score=a.snapshot().match!!
        assertEquals(20000,score.breakMillis)
        assertEquals(30,score.seconds)
        assertEquals(score.scene.khaj,b.snapshot().match!!.scene.khaj)
        val next=clients.first { it.snapshot().match!!.run { turn==seat } }
        assertTrue(next.snapshot().match!!.scene.moves.isEmpty())
        val pending=next.snapshot().match!!.scene
        assertTrue(pending.cards.isEmpty())
        assertTrue(pending.hand.isEmpty())
        val action=Command(Op.PLAY,id=score.id,seq=49,value="SA")
        arena.command(next,action)
        assertEquals(48,next.snapshot().match!!.seq)
        t+=2000
        arena.close(b)
        t+=10_000
        arena.open(ArenaService.Client(b.user))
        assertEquals(18000,a.snapshot().match!!.breakMillis)
        t+=18000
        arena.tick()
        assertEquals(0,a.snapshot().match!!.breakMillis)
        assertEquals(30,a.snapshot().match!!.seconds)
        assertEquals(4,a.snapshot().match!!.scene.cards.size)
    }
}
