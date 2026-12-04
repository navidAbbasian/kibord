package com.navidabbasian.kibord.server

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

    private fun repo(): PgUserRepository {
        assumeNotNull(url)
        val ds = Db.dataSource(ServerConfig(0, url!!, System.getenv("TEST_DB_USER") ?: "postgres", System.getenv("TEST_DB_PASSWORD") ?: "", "x".repeat(40)))
        ds.connection.use { c -> c.createStatement().use { it.execute("drop table if exists users, schema_migrations cascade") } }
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
}
