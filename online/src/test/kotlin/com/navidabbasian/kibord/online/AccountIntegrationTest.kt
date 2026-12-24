package com.navidabbasian.kibord.online

import com.navidabbasian.kibord.protocol.LoginRequest
import com.navidabbasian.kibord.protocol.RegisterRequest
import com.navidabbasian.kibord.server.Deps
import com.navidabbasian.kibord.server.InMemoryUserRepository
import com.navidabbasian.kibord.server.ServerConfig
import com.navidabbasian.kibord.server.module
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL

/** همان قرارداد تولید، با سرور موقت روی لوپ‌بک و بدون کاربر یا دادهٔ بیرونی. */
class AccountIntegrationTest {
    @Test fun androidClientToKtor() = runBlocking {
        val deps = Deps(ServerConfig(0, "", "", "", "x".repeat(48)), InMemoryUserRepository())
        val server = embeddedServer(Netty, port = 0, host = "127.0.0.1") {
            module(deps)
        }.start(wait = false)
        try {
            val port = server.engine.resolvedConnectors().single().port
            val client = AccountApi { url ->
                check(url.host == "play.filamid.ir" && url.protocol == "https")
                URL("http://127.0.0.1:$port" + url.file).openConnection() as HttpURLConnection
            }

            val request = RegisterRequest("sara_4", "test-only", "سارا")
            assertTrue(client.usernameAvailable(request.username))
            val auth = client.register(request)
            assertFalse(client.usernameAvailable(request.username))
            assertFalse(auth.user.isGuest)
            assertEquals(auth.user, client.me(auth.token))
            assertEquals("سارا", auth.user.displayName)
            val repeated = runCatching { client.register(request) }.exceptionOrNull()
            assertEquals(409, (repeated as ApiFailure).status)

            val login = client.login(LoginRequest(request.username, request.password))
            assertEquals(auth.user, login.user)
            assertEquals(auth.user, client.me(login.token))
            val guest = client.guest()
            assertTrue(guest.user.isGuest)
            assertEquals(guest.user, client.me(guest.token))
            assertNotEquals(auth.user.id, guest.user.id)
            assertEquals("cat",client.changeAvatar(auth.token,"cat",null).avatar)
            val jpeg = requireNotNull(javaClass.getResourceAsStream("/portrait-256.jpg")).use { it.readBytes() }
            val photo=client.changeAvatar(auth.token,"photo",jpeg)
            assertEquals(photo,client.login(LoginRequest(request.username,request.password)).user)
            val copy=client.avatarPhoto(guest.token,photo.avatar)
            assertTrue(copy.size>100)
            assertArrayEquals(byteArrayOf(-1,-40),copy.copyOf(2))
            assertEquals("",client.changeAvatar(auth.token,"",null).avatar)
            val removed=runCatching { client.avatarPhoto(guest.token,photo.avatar) }.exceptionOrNull()
            assertEquals(404,(removed as ApiFailure).status)
        } finally {
            server.stop(100, 500)
        }
    }
}
