package com.navidabbasian.kibord.online

import com.navidabbasian.kibord.protocol.LoginRequest
import com.navidabbasian.kibord.protocol.RegisterRequest
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.LinkedBlockingQueue

class AccountApiTest {
    private val client = AccountApi { url ->
        assertEquals("https", url.protocol)
        assertEquals("play.filamid.ir", url.host)
        val (status, body) = responses.remove()
        object : HttpURLConnection(url) {
            private val sent = ByteArrayOutputStream()
            override fun connect() = Unit
            override fun usingProxy() = false
            override fun getResponseCode() = status
            override fun getInputStream() = body.byteInputStream()
            override fun getErrorStream() = body.byteInputStream()
            override fun getOutputStream() = sent
            override fun disconnect() {
                assertFalse(instanceFollowRedirects)
                requests.add(Request(requestMethod, url.file, getRequestProperty("Authorization"), sent.toString("UTF-8")))
            }
        }
    }
    private val player = """{"id":"id","username":"player","displayName":"بازیکن","isGuest":false,"extra":42}"""
    private val auth = """{"token":"session","user":$player}"""
    private data class Request(val method: String, val path: String, val auth: String?, val body: String)
    private val requests = LinkedBlockingQueue<Request>()
    private val responses = LinkedBlockingQueue<Pair<Int, String>>()

    @Test fun v1RegisterLoginAndProfileUseCorrectPayloads() = runBlocking {
        responses.add(201 to auth)
        val registration = RegisterRequest("player", "a password", "بازیکن")
        val created = client.register(registration)
        assertEquals("بازیکن", created.user.displayName)
        val post = requests.remove()
        assertEquals("POST", post.method)
        assertEquals("/api/v1/auth/register", post.path)
        assertNull(post.auth)
        assertEquals(registration, Json.decodeFromString<RegisterRequest>(post.body))

        responses.add(200 to auth)
        val login = LoginRequest("player", "a password")
        val signedIn = client.login(login)
        val request = requests.remove()
        assertEquals("/api/v1/auth/login", request.path)
        assertEquals(login, Json.decodeFromString<LoginRequest>(request.body))
        assertEquals(created, signedIn)

        responses.add(200 to player)
        assertEquals(created.user, client.me(created.token))
        assertEquals(Request("GET", "/api/v1/me", "Bearer session", ""), requests.remove())
    }

    @Test fun guestAndServerRejections() = runBlocking {
        responses.add(201 to auth.replace("false", "true"))
        assertTrue(client.guest().user.isGuest)
        assertEquals(Request("POST", "/api/v1/auth/guest", null, "{}"), requests.remove())
        responses.add(409 to """{"error":"تکراری","code":"taken"}""")
        val failure = runCatching { client.register(RegisterRequest("player", "example")) }.exceptionOrNull()
        assertEquals("taken", (failure as ApiFailure).code)
        assertEquals(409, failure.status)
    }

    @Test fun redirectsAndMalformedSuccessAreRejected() = runBlocking {
        responses.add(302 to "redirect")
        assertTrue(runCatching { client.me("session") }.exceptionOrNull() is ApiFailure)
        assertEquals(1, requests.size)
        responses.add(200 to "<html>bad gateway</html>")
        assertTrue(runCatching { client.me("session") }.exceptionOrNull() is ApiFailure)
    }
}
