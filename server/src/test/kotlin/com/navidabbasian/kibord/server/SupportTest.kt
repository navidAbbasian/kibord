package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.Validation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SupportTest {
    @Test fun passwordHashVerifies() {
        val h = PasswordHasher.hash("رمز-خوب-123")
        assertTrue(PasswordHasher.verify("رمز-خوب-123", h))
        assertFalse(PasswordHasher.verify("رمز-بد", h))
        assertFalse(PasswordHasher.verify("x", "garbage"))
    }

    @Test fun passwordHashIsSalted() {
        assertNotEquals(PasswordHasher.hash("same"), PasswordHasher.hash("same"))
    }

    @Test fun rateLimiterAllowsThenBlocksThenRecovers() {
        var t = 0L
        val rl = RateLimiter(limit = 2, windowMs = 1000, now = { t })
        assertTrue(rl.allow("a")); assertTrue(rl.allow("a")); assertFalse(rl.allow("a"))
        assertTrue(rl.allow("b"))          // کلیدها مستقل‌اند
        t = 1001
        assertTrue(rl.allow("a"))          // پنجره گذشت
    }

    @Test fun validation() {
        assertNull(Validation.username("ali_1"))
        assertEquals("ali_1", Validation.normalizeUsername("  ALI_1 "))
        assertEquals("fallback", Validation.displayName("   ", "fallback"))
        assertEquals("علی رضا", Validation.displayName("  علی   رضا ", "x"))
    }

    @Test fun configRefusesUnsafeSecretsInProduction() {
        val base = mapOf("DB_URL" to "jdbc:postgresql://h/db", "DB_USER" to "u", "DB_PASSWORD" to "p")
        try { ServerConfig.fromEnv(base); fail() } catch (_: IllegalStateException) {}
        try { ServerConfig.fromEnv(base + ("JWT_SECRET" to "short")); fail() } catch (_: IllegalArgumentException) {}
        val dev = ServerConfig.fromEnv(base + ("APP_ENV" to "dev"))
        assertEquals(8080, dev.port)
        val prod = ServerConfig.fromEnv(base + ("JWT_SECRET" to "y".repeat(40)) + ("PORT" to "9000"))
        assertEquals(9000, prod.port)
    }
}
