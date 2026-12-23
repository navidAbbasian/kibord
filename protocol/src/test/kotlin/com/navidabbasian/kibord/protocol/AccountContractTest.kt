package com.navidabbasian.kibord.protocol

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class AccountContractTest {
    @Test fun versionOneWireNamesAndOptionalNameAreStable() {
        val request = RegisterRequest("alice", "secret")
        assertEquals("""{"username":"alice","password":"secret"}""", Json.encodeToString(request))
        val response = Json.decodeFromString<AuthResponse>(
            """{"token":"abc","user":{"id":"1","username":"alice","displayName":"آلیس","isGuest":false}}"""
        )
        assertEquals("آلیس", response.user.displayName)
        assertFalse(response.user.isGuest)
    }

    @Test fun namesRejectHiddenControlsAndAbuseWithoutBlockingPersianSpacing() {
        assertNull(Validation.displayNameError("  علی‌رضا ۲  "))
        assertNull(Validation.displayNameError(null))
        assertNotNull(Validation.displayNameError("ali\u202Eadmin"))
        assertNotNull(Validation.displayNameError("بی‌شعور"))
        assertNotNull(Validation.displayNameError("  ا ح م ق "))
        assertNotNull(Validation.displayNameError("h".repeat(25)))
        assertNotNull(Validation.username("asshole_3"))
    }

    @Test fun validationMatchesUsernameAndPasswordBounds() {
        assertNull(Validation.username("a_1"))
        assertNull(Validation.username("a".repeat(24)))
        assertNotNull(Validation.username("a".repeat(25)))
        assertNotNull(Validation.username("guest_foo"))
        assertNotNull(Validation.password("a".repeat(5)))
        assertNull(Validation.password("a".repeat(6)))
        assertNull(Validation.password("a".repeat(100)))
        assertNotNull(Validation.password("a".repeat(101)))
    }
}
