package com.navidabbasian.kibord.online

import com.navidabbasian.kibord.protocol.AuthResponse
import com.navidabbasian.kibord.protocol.LoginRequest
import com.navidabbasian.kibord.protocol.RegisterRequest
import com.navidabbasian.kibord.protocol.UserDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val player = UserDto("1", "sara_4", "سارا", false)
    private val guest = UserDto("2", "guest_1", "مهمان", true)
    private val store = FakeStore()
    private val api = FakeApi()

    private class FakeStore : SessionStore {
        var saved: String? = null
        var unavailable = false
        override fun read(): String? = saved
        override fun save(token: String): Boolean {
            if (unavailable) throw IOException()
            saved = token
            return true
        }
        override fun clear() { saved = null }
    }

    private inner class FakeApi : OnlineBackend {
        val requests = mutableListOf<Any>()
        var fail: Exception? = null
        private fun record(request: Any) {
            requests.add(request)
            fail?.let { throw it }
        }
        override suspend fun usernameAvailable(name: String): Boolean {
            record(name)
            return name != "taken"
        }
        override suspend fun changeAvatar(token: String, key: String, jpeg: ByteArray?): UserDto {
            record(key)
            return player.copy(avatar=key)
        }
        override suspend fun me(token: String): UserDto {
            record(token)
            return if (token == "guest-session") guest else player
        }
        override suspend fun login(request: LoginRequest): AuthResponse {
            record(request)
            return AuthResponse("session", player)
        }
        override suspend fun register(request: RegisterRequest): AuthResponse {
            record(request)
            return AuthResponse("session", player)
        }
        override suspend fun guest(): AuthResponse {
            record("guest")
            return AuthResponse("guest-session", guest)
        }
    }

    private fun drain() = dispatcher.scheduler.advanceUntilIdle()
    private fun open() = AccountViewModel(api, store, dispatcher).also { drain() }
    @Before fun setup() = Dispatchers.setMain(dispatcher)
    @After fun reset() = Dispatchers.resetMain()

    @Test fun failedAvatarChangePreservesExistingPortraitAndSession() {
        val model=open()
        model.login("sara_4","test-only")
        drain()
        var saved=0
        model.changeAvatar("owl",null) { saved++ }
        model.changeAvatar("bear",null) { saved++ }
        drain()
        assertEquals(1,saved)
        assertEquals("owl",model.state.value.user!!.avatar)
        api.fail=IOException()
        model.changeAvatar("fox",null) { saved++ }
        drain()
        assertEquals(1,saved)
        assertEquals("owl",model.state.value.user!!.avatar)
        assertNotNull(model.state.value.error)
        assertEquals("session",store.saved)
    }

    @Test fun noSessionSkipsNetworkAndBadFieldsNeverLeaveDevice() {
        val model = open()
        assertEquals(AccountState(), model.state.value)
        for (u in listOf("guest_42", "نام", "ab", "admin", "name!")) {
            model.register(u, "123456", "")
            assertNotNull(model.state.value.error)
        }
        model.register("sara_4", "123", "")
        model.login("", "")
        drain()
        assertTrue(api.requests.isEmpty())
    }

    @Test fun registerNormalizesNameButPreservesPasswordAndAvoidsDoubleSubmit() {
        val model = open()
        model.register(" SARA_4 ", " pass ", " سارا ")
        model.guest()
        assertEquals(AccountAction.REGISTER, model.state.value.busy)
        drain()
        assertEquals(listOf(RegisterRequest("sara_4", " pass ", "سارا")), api.requests)
        assertEquals(player, model.state.value.user)
        assertEquals("session", store.saved)
        val restored = open()
        assertEquals(player, restored.state.value.user)
        assertEquals("session", api.requests.last())
        restored.logout()
        drain()
        assertNull(store.saved)
        assertEquals(AccountState(), open().state.value)
    }

    @Test fun guestResumesWithoutCreatingAnotherAndSurvivesFailedSwitch() {
        val model = open()
        model.guest()
        model.guest()
        drain()
        assertEquals(guest, model.state.value.user)
        val restored = open()
        assertEquals(listOf("guest", "guest-session"), api.requests)
        api.fail = ApiFailure(409, "taken")
        restored.register("test_user", "secret", "")
        drain()
        assertEquals(guest, restored.state.value.user)
        assertEquals("guest-session", store.saved)
        assertTrue(restored.state.value.error!!.contains("گرفته"))
        api.fail = null
        restored.login(" SARA_4 ", " secret")
        drain()
        assertEquals(LoginRequest("sara_4", " secret"), api.requests.last())
        assertEquals(player, restored.state.value.user)
        assertEquals("session", store.saved)
    }

    @Test fun connectionErrorsKeepSavedSessionOnlyUnauthorizedDiscardsIt() {
        store.saved = "session"
        api.fail = IOException()
        val model = open()
        assertTrue(model.state.value.retryRestore)
        assertEquals("session", store.saved)
        api.fail = null
        model.restore()
        drain()
        assertEquals(player, model.state.value.user)
        api.fail = ApiFailure(401, "unauthorized")
        val expired = open().state.value
        assertNull(expired.user)
        assertFalse(expired.retryRestore)
        assertNotNull(expired.error)
        assertNull(store.saved)
    }

    @Test fun availabilityIsExplicitAndClearedOnEdit() {
        val model = open()
        model.checkUsername("ab")
        assertTrue(api.requests.isEmpty())
        model.checkUsername(" Free_1 ")
        drain()
        assertEquals("free_1", model.state.value.availableName)
        model.clearError()
        assertNull(model.state.value.availableName)
        model.checkUsername("taken")
        drain()
        assertTrue(model.state.value.error!!.contains("گرفته"))
        assertNull(store.saved)
    }

    @Test fun loginErrorsAndRateLimitsAreRecoverable() {
        val model = open()
        api.fail = ApiFailure(401, "invalid_credentials")
        model.login("sara_4", "wrong!")
        drain()
        assertNull(model.state.value.busy)
        assertTrue(model.state.value.error!!.contains("اشتباه"))
        api.fail = ApiFailure(429, "rate_limited")
        model.guest()
        drain()
        assertTrue(model.state.value.error!!.contains("دقیقه"))
        assertNull(store.saved)
    }

    @Test fun storageUnavailableKeepsOnlyInMemorySession() {
        store.unavailable = true
        val model = open()
        model.guest()
        drain()
        assertNull(store.saved)
        assertTrue(model.state.value.temporary)
        assertEquals(guest, model.state.value.user)
        model.restore()
        drain()
        assertEquals("guest-session", api.requests.last())
        assertNull(open().state.value.user)
    }
}
