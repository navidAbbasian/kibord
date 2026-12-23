package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.DoozEnd
import com.navidabbasian.kibord.protocol.DoozScore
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
}
