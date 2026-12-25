package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.*
import com.navidabbasian.kibord.protocol.AvailabilityResponse
import com.navidabbasian.kibord.protocol.LoginRequest
import com.navidabbasian.kibord.protocol.RegisterRequest
import com.navidabbasian.kibord.protocol.UserDto
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiTest {
    @Test fun contentBanksValidateAndCache() = run { c ->
        for (bank in Bank.entries) {
            val url="/api/v1/content/"+bank.file
            val response=c.get(url)
            assertEquals(200,response.status.value)
            val raw=response.bodyAsText()
            val test=BankItem("نمونه تازه برای آزمون",when(bank) {
                Bank.PAIR -> listOf("مشابه")
                Bank.TABOO -> List(5) { "واژه$it" }
                else -> emptyList()
            },when(bank) { Bank.DOR -> 1; Bank.GANDEGOO -> 20; Bank.SEDA -> 2; else -> 0 },
                bank.categories(raw).keys.firstOrNull().orEmpty())
            assertEquals(null,bank.error(test))
            val merged=bank.merge(raw,listOf(test))
            assertTrue(test.text in merged)
            assertEquals(merged,bank.merge(merged,listOf(test)))
            assertEquals(304,c.get(url){ header("If-None-Match",response.headers["ETag"]!!) }.status.value)
        }
        val url="/api/v1/content/suggestions"
        assertEquals(401,c.post(url).status.value)
        val token=register(c).body<AuthResponse>().token
        suspend fun send(word:String)=c.post(url){
            header("Authorization","Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(BankProposal("spy",listOf(BankItem(word))))
        }
        assertEquals(400,send("").status.value)
        assertEquals("pending",send("فضاپیمای آزمایش").body<BankReceipt>().status)
        assertEquals("duplicate",send("فضاپیمای آزمایش").body<BankReceipt>().status)
    }

    private val config = ServerConfig(port = 0, dbUrl = "", dbUser = "", dbPassword = "", jwtSecret = "x".repeat(40))

    private fun fresh(limit: Int = 100) = Deps(
        config, InMemoryUserRepository(),
        authLimiter = RateLimiter(limit, 60_000), guestLimiter = RateLimiter(limit, 60_000),
    )

    private fun run(deps: Deps = fresh(), block: suspend ApplicationTestBuilder.(io.ktor.client.HttpClient) -> Unit) = testApplication {
        application { module(deps) }
        val client = createClient {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            install(WebSockets)
        }
        block(client)
    }

    private suspend fun register(c: io.ktor.client.HttpClient, u: String = "ali_1", p: String = "secret1") =
        c.post("/api/v1/auth/register") { contentType(ContentType.Application.Json); setBody(RegisterRequest(u, p, "علی")) }

    @Test fun avatarPhotoIsAuthenticatedReencodedAndReplaced() = run { c ->
        val url="/api/v1/me/avatar"
        val token=register(c).body<AuthResponse>().token
        val header="Bearer $token"
        assertEquals(401,c.post("$url/bear").status.value)
        assertEquals(400,c.post("$url/no-such"){ header("Authorization",header) }.status.value)
        suspend fun photo(bytes:ByteArray)=c.post("$url/photo") {
            header("Authorization",header)
            contentType(ContentType.Image.JPEG)
            setBody(bytes)
        }
        fun jpeg(n:Int) = java.io.ByteArrayOutputStream().also {
            javax.imageio.ImageIO.write(java.awt.image.BufferedImage(n,n,1),"jpeg",it)
        }.toByteArray()
        assertEquals("lion",c.post("$url/lion"){ header("Authorization",header) }.body<UserDto>().avatar)
        assertEquals(400,photo(byteArrayOf(1,2,3)).status.value)
        assertEquals(400,photo(jpeg(300)).status.value)
        assertEquals(413,photo(ByteArray(131073)).status.value)
        assertEquals("lion",c.get("/api/v1/me"){ header("Authorization",header) }.body<UserDto>().avatar)
        val marker = "original_metadata_should_not_survive"
        val key=photo(jpeg(256)+marker.toByteArray()).body<UserDto>().avatar
        val resource="/api/v1/avatars/$key"
        assertEquals(401,c.get(resource).status.value)
        val encoded=c.get(resource){ header("Authorization",header) }.body<ByteArray>()
        assertFalse(String(encoded).contains(marker))
        assertEquals(256,javax.imageio.ImageIO.read(encoded.inputStream()).width)
        assertEquals("",c.post("$url/default"){ header("Authorization",header) }.body<UserDto>().avatar)
        assertEquals(404,c.get(resource){ header("Authorization",header) }.status.value)
    }

    @Test fun healthIsOk() = run { c ->
        val r = c.get("/health")
        assertEquals(HttpStatusCode.OK, r.status)
        assertTrue(r.bodyAsText().contains("\"status\":\"ok\""))
    }

    @Test fun registerThenMe() = run { c ->
        val r = register(c)
        assertEquals(HttpStatusCode.Created, r.status)
        val auth = r.body<AuthResponse>()
        assertEquals("ali_1", auth.user.username)
        assertFalse(auth.user.isGuest)
        val me = c.get("/api/v1/me") { header("Authorization", "Bearer ${auth.token}") }
        assertEquals(HttpStatusCode.OK, me.status)
        assertEquals("ali_1", me.body<UserDto>().username)
    }

    @Test fun usernameIsCaseInsensitiveAndUnique() = run { c ->
        assertEquals(HttpStatusCode.Created, register(c, "Sara_9").status)
        assertEquals(HttpStatusCode.Conflict, register(c, "sara_9").status)
        assertEquals(HttpStatusCode.Conflict, register(c, "  SARA_9 ").status)
    }

    @Test fun validationRejectsBadInput() = run { c ->
        assertEquals(HttpStatusCode.BadRequest, register(c, "ab").status)        // کوتاه
        assertEquals(HttpStatusCode.BadRequest, register(c, "با فارسی").status)   // نویسه‌ی غیرمجاز
        assertEquals(HttpStatusCode.BadRequest, register(c, "admin").status)     // رزرو
        assertEquals(HttpStatusCode.BadRequest, register(c, "guest_abc").status) // پیشوند مهمان
        assertEquals(HttpStatusCode.BadRequest, register(c, "good_name", "123").status) // رمز کوتاه
    }

    @Test fun loginWorksAndWrongPasswordFails() = run { c ->
        register(c)
        val ok = c.post("/api/v1/auth/login") { contentType(ContentType.Application.Json); setBody(LoginRequest("ALI_1", "secret1")) }
        assertEquals(HttpStatusCode.OK, ok.status)
        val bad = c.post("/api/v1/auth/login") { contentType(ContentType.Application.Json); setBody(LoginRequest("ali_1", "wrong!!")) }
        assertEquals(HttpStatusCode.Unauthorized, bad.status)
        val missing = c.post("/api/v1/auth/login") { contentType(ContentType.Application.Json); setBody(LoginRequest("nobody", "secret1")) }
        assertEquals(HttpStatusCode.Unauthorized, missing.status)
        // پیام برای «کاربر نبود» و «رمز غلط» یکی است (شناسایی یوزرنیم ممکن نشود)
        assertEquals(bad.bodyAsText(), missing.bodyAsText())
    }

    @Test fun guestGetsATokenButCannotLoginWithPassword() = run { c ->
        val r = c.post("/api/v1/auth/guest")
        assertEquals(HttpStatusCode.Created, r.status)
        val auth = r.body<AuthResponse>()
        assertTrue(auth.user.isGuest)
        assertTrue(auth.user.username.startsWith("guest_"))
        val me = c.get("/api/v1/me") { header("Authorization", "Bearer ${auth.token}") }
        assertEquals(HttpStatusCode.OK, me.status)
        val login = c.post("/api/v1/auth/login") { contentType(ContentType.Application.Json); setBody(LoginRequest(auth.user.username, "anything")) }
        assertEquals(HttpStatusCode.Unauthorized, login.status)
    }

    @Test fun meNeedsAValidToken() = run { c ->
        assertEquals(HttpStatusCode.Unauthorized, c.get("/api/v1/me").status)
        assertEquals(HttpStatusCode.Unauthorized, c.get("/api/v1/me") { header("Authorization", "Bearer not.a.token") }.status)
    }

    @Test fun usernameAvailability() = run { c ->
        assertTrue(c.get("/api/v1/auth/username-available?u=free_one").body<AvailabilityResponse>().available)
        register(c, "free_one")
        assertFalse(c.get("/api/v1/auth/username-available?u=free_one").body<AvailabilityResponse>().available)
        assertFalse(c.get("/api/v1/auth/username-available?u=ab").body<AvailabilityResponse>().available)
    }

    @Test fun authEndpointsAreRateLimited() = run(fresh(limit = 3)) { c ->
        repeat(3) { c.post("/api/v1/auth/login") { contentType(ContentType.Application.Json); setBody(LoginRequest("x_user", "wrong!!")) } }
        val r = c.post("/api/v1/auth/login") { contentType(ContentType.Application.Json); setBody(LoginRequest("x_user", "wrong!!")) }
        assertEquals(HttpStatusCode.TooManyRequests, r.status)
    }

    @Test fun websocketSaysHelloAndPongs() = run { c ->
        val token = register(c).body<AuthResponse>().token
        c.webSocket("/ws/v1", request = { header("Authorization", "Bearer $token") }) {
            val hello = withTimeout(5_000) { (incoming.receive() as Frame.Text).readText() }
            assertTrue(hello.contains("\"type\":\"hello\""))
            send(Frame.Text("ping"))
            assertEquals("pong", withTimeout(5_000) { (incoming.receive() as Frame.Text).readText() })
        }
    }

    @Test fun websocketRejectsMissingToken() = run { c ->
        var closed = false
        runCatching {
            c.webSocket("/ws/v1") {
                val f = withTimeout(5_000) { incoming.receiveCatching().getOrNull() }
                closed = f == null || f is Frame.Close
            }
        }.onFailure { closed = true }
        assertTrue(closed)
    }
}
