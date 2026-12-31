package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.ArenaWire
import com.navidabbasian.kibord.protocol.DoozRequest
import com.navidabbasian.kibord.protocol.DoozWire
import io.ktor.server.application.ApplicationStopping
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.sql.SQLException
import com.navidabbasian.kibord.protocol.AvailabilityResponse
import com.navidabbasian.kibord.protocol.ErrorResponse
import com.navidabbasian.kibord.protocol.LoginRequest
import com.navidabbasian.kibord.protocol.RegisterRequest
import com.navidabbasian.kibord.protocol.Validation
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.auth.principal
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.response.header
import com.navidabbasian.kibord.protocol.RecoveryRequest
import com.navidabbasian.kibord.protocol.RecoveryResult
import io.ktor.server.routing.RoutingCall
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.pingPeriod
import io.ktor.server.websocket.timeout
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory
import java.security.SecureRandom
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

/** وابستگی‌های سرور — در تست‌ها نسخه‌ی درون‌حافظه تزریق می‌شود. */
class Deps(
    val config: ServerConfig,
    val users: UserRepository,
    val jwt: JwtService = JwtService(config),
    val authLimiter: RateLimiter = RateLimiter(limit = 10, windowMs = 60_000),
    val guestLimiter: RateLimiter = RateLimiter(limit = 15, windowMs = 60_000),
    val dooz: DoozService = DoozService(MemoryDoozStore()),
    val arena: ArenaService? = null,
    val deleteLimiter: RateLimiter = RateLimiter(4, 60_000),
    val library: ContentLibrary = ContentLibrary(),
    val contentLimiter: RateLimiter = RateLimiter(12,60_000),
    val avatarLimiter: RateLimiter = RateLimiter(12, 60_000),
    val moves: RateLimiter = RateLimiter(40, 5_000),
    val connections: ConnectionRegistry = ConnectionRegistry(),
    val rolloutCheck:String = "not-run",
)

private val log = LoggerFactory.getLogger("kibord.server")

/** یک رمز ساختگی تا زمان پاسخ برای «کاربر ناموجود» با «رمز غلط» یکی باشد (جلوگیری از شناسایی یوزرنیم‌ها) */
private val DUMMY_HASH: String by lazy { PasswordHasher.hash("dummy-password") }

private val guestRandom = SecureRandom()

private fun io.ktor.server.application.ApplicationCall.clientIp(): String =
    // پشت Traefik هستیم؛ آخرین مقدار را پروکسیِ خودمان اضافه کرده و قابل جعل نیست
    request.headers["X-Forwarded-For"]?.substringAfterLast(',')?.trim()?.takeIf { it.isNotEmpty() }
        ?: request.local.remoteHost

internal suspend fun RoutingCall.fail(status: HttpStatusCode, code: String, message: String) =
    respond(status, ErrorResponse(error = message, code = code))

internal suspend fun Deps.validUser(token:String?):User? {
    val claims=token?.let { runCatching { jwt.verifier.verify(it) }.getOrNull() } ?: return null
    return validAccount(claims.subject,claims.getClaim("version").asInt())
}

private suspend fun Deps.validAccount(subject:String?,version:Int?):User? {
    val id=runCatching { UUID.fromString(subject) }.getOrNull() ?: return null
    return withContext(Dispatchers.IO) { users.findById(id) }?.takeIf { it.authVersion==(version ?: 0) }
}

private fun recoveryDigest(code:String)=java.security.MessageDigest.getInstance("SHA-256").digest(code.toByteArray())

fun Application.module(deps: Deps) {
    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true; encodeDefaults = true }) }
    install(CallLogging)
    install(StatusPages) {
        exception<Throwable> { call, cause ->
            log.error("خطای پیش‌بینی‌نشده", cause)
            call.respond(HttpStatusCode.InternalServerError, ErrorResponse("خطای داخلی سرور", "internal"))
        }
    }
    install(WebSockets) {
        pingPeriod = 4.seconds
        timeout = 6.seconds
        maxFrameSize = 4096
    }
    install(Authentication) {
        jwt("auth") {
            authHeader { call ->
                val request = call.request
                val path = request.local.uri.substringBefore('?')
                val webWrite = path == "/api/v1/identity" || path == "/api/v1/me/recovery" || path == "/api/v1/content/personal" || path == "/api/v1/content/suggestions" || path.startsWith("/api/v1/me/avatar/")
                if (webWrite && request.local.method == io.ktor.http.HttpMethod.Post && request.headers["X-KiBord-Web"] == "1") {
                    if (call.webOrigin()) call.browserToken()?.let { io.ktor.http.auth.HttpAuthHeader.Single("Bearer",it) } else null
                } else request.headers["Authorization"]?.let { io.ktor.http.auth.parseAuthorizationHeader(it) }
            }
            verifier(deps.jwt.verifier)
            validate { cred -> deps.validAccount(cred.payload.subject,cred.payload.getClaim("version").asInt())?.let { JWTPrincipal(cred.payload) } }
            challenge { _, _ -> call.respond(HttpStatusCode.Unauthorized, ErrorResponse("ورود لازم است", "unauthorized")) }
        }
    }

    val lanInvites=LanInvites()
    val lanCreates=RateLimiter(24,60_000)
    val lanRequests=RateLimiter(1200,60_000)
    val identityRooms=IdentityRooms()
    val timer = launch(Dispatchers.IO) {
        while (isActive) {
            delay(500)
            try {
                identityRooms.clean()
                lanInvites.clean()
                deps.dooz.tick()
                deps.arena?.tick()
            } catch (e: SQLException) {
                log.warn("Game storage temporarily unavailable", e)
            } catch (e: RuntimeException) {
                if (!isActive) throw e
                log.error("Game timer event failed",e)
            }
        }
    }
    monitor.subscribe(ApplicationStopping) { timer.cancel(); deps.arena?.shutdown() }

    val releaseInfo = java.util.Properties().apply {
        checkNotNull(Deps::class.java.getResourceAsStream("/kibord-release.properties")).use { load(it) }
    }
    routing {
        webApp(deps)
        webSocket("/ws/lan-bridge") {
            if(call.webOrigin() && lanRequests.allow(call.clientIp()))lanInvites.bridge(this)
        }
        post("/api/v1/web/lan-invite") {
            if (!call.webOrigin() || call.request.headers["X-KiBord-Web"]!="1")
                return@post call.respond(HttpStatusCode.Forbidden)
            if (!lanRequests.allow(call.clientIp())) return@post call.respond(HttpStatusCode.TooManyRequests)
            val bytes=call.request.headers["Content-Length"]?.toLongOrNull()
            if(bytes==null||bytes !in 1L..12288L)return@post call.respond(HttpStatusCode.BadRequest)
            val msg=call.receive<LanSignal>()
            if(msg.op=="create" && !lanCreates.allow(call.clientIp()))return@post call.respond(HttpStatusCode.TooManyRequests)
            val reply=lanInvites.signal(msg)?:return@post call.respond(HttpStatusCode.NotFound)
            call.respond(reply)
        }
        get("/health") {
            val db = withContext(Dispatchers.IO) { deps.users.ping() }
            call.respond(
                if (db) HttpStatusCode.OK else HttpStatusCode.ServiceUnavailable,
                mapOf(
                    "arena" to if (deps.arena == null) "0" else "2",
                    "rolloutCheck" to deps.rolloutCheck,
                    "release" to releaseInfo.getProperty("name"),
                    "androidCode" to releaseInfo.getProperty("code"),
                    "webBuild" to releaseInfo.getProperty("web"), "avatars" to "1", "turns" to "2", "collection" to "2", "unoPenalty" to "1",
                    "modernCards" to if (deps.arena == null) "0" else "1",
                    "unoModes" to if (deps.arena == null) "0" else "2",
                    "variants" to if (deps.arena == null) "0" else "1",
                    "cards" to if (deps.arena == null) "0" else "2",
                    "dooz" to "1",
                    "status" to if (db) "ok" else "degraded",
                    "db" to db.toString(),
                    "online" to deps.connections.count().toString(),
                ) + deps.arena?.activity().orEmpty(),
            )
        }

        route("/api/v1") {
            bankDownloads(deps)
            route("/auth") {
                get("/username-available") {
                    val u = Validation.normalizeUsername(call.request.queryParameters["u"].orEmpty())
                    if (!deps.authLimiter.allow("avail:" + call.clientIp())) return@get call.fail(HttpStatusCode.TooManyRequests, "rate_limited", "کمی بعد دوباره امتحان کن")
                    val ok = Validation.username(u) == null && !withContext(Dispatchers.IO) { deps.users.usernameTaken(u) }
                    call.respond(AvailabilityResponse(ok))
                }

                post("/register") {
                    if (call.request.headers["X-KiBord-Web"]=="1" && !call.webOrigin()) return@post call.respond(HttpStatusCode.Forbidden)
                    if (!deps.authLimiter.allow("reg:" + call.clientIp())) return@post call.fail(HttpStatusCode.TooManyRequests, "rate_limited", "تلاش‌های زیاد؛ کمی بعد دوباره امتحان کن")
                    val req = call.receive<RegisterRequest>()
                    val username = Validation.normalizeUsername(req.username)
                    Validation.username(username)?.let { return@post call.fail(HttpStatusCode.BadRequest, "bad_username", it) }
                    Validation.password(req.password)?.let { return@post call.fail(HttpStatusCode.BadRequest, "bad_password", it) }
                    Validation.displayNameError(req.displayName)?.let { return@post call.fail(HttpStatusCode.BadRequest, "bad_display_name", it) }
                    val guestToken = if (call.request.headers["X-KiBord-Web"]=="1" && call.webOrigin())
                        call.browserToken() else call.request.headers["Authorization"]?.removePrefix("Bearer ")?.trim()
                    val guest = guestToken?.let(deps.jwt::userIdOf)
                    val hash = withContext(Dispatchers.Default) { PasswordHasher.hash(req.password) }
                    val user = withContext(Dispatchers.IO) {
                        deps.users.register(username, Validation.displayName(req.displayName, username), hash,guest)
                    } ?: return@post call.fail(HttpStatusCode.Conflict, "taken", "این یوزرنیم قبلاً گرفته شده")
                    call.signedIn(deps,user,HttpStatusCode.Created)
                }

                post("/recover") {
                    if(!deps.authLimiter.allow("recover:"+call.clientIp()))return@post call.respond(HttpStatusCode.TooManyRequests)
                    val users=deps.users as? PgUserRepository ?: return@post call.respond(HttpStatusCode.NotFound)
                    val req=call.receive<RecoveryRequest>()
                    Validation.password(req.password)?.let { return@post call.fail(HttpStatusCode.BadRequest,"bad_password",it) }
                    val name=Validation.normalizeUsername(req.username)
                    if(!req.code.matches(Regex("[a-f0-9]{32}")) || Validation.username(name)!=null)
                        return@post call.fail(HttpStatusCode.BadRequest,"invalid","نام یا کد بازیابی معتبر نیست")
                    val hash=withContext(Dispatchers.Default){PasswordHasher.hash(req.password)}
                    val id=withContext(Dispatchers.IO){users.resetPassword(name,recoveryDigest(req.code),hash)}
                        ?:return@post call.fail(HttpStatusCode.BadRequest,"invalid","نام یا کد بازیابی معتبر نیست")
                    deps.connections.revoke(id)
                    call.respond(RecoveryResult())
                }

                post("/login") {
                    if (call.request.headers["X-KiBord-Web"]=="1" && !call.webOrigin()) return@post call.respond(HttpStatusCode.Forbidden)
                    if (!deps.authLimiter.allow("login:" + call.clientIp())) return@post call.fail(HttpStatusCode.TooManyRequests, "rate_limited", "تلاش‌های زیاد؛ کمی بعد دوباره امتحان کن")
                    val req = call.receive<LoginRequest>()
                    val found = withContext(Dispatchers.IO) { deps.users.findByUsername(Validation.normalizeUsername(req.username)) }
                    val ok = withContext(Dispatchers.Default) { PasswordHasher.verify(req.password, found?.passwordHash ?: DUMMY_HASH) }
                    if (found == null || found.passwordHash == null || !ok) {
                        return@post call.fail(HttpStatusCode.Unauthorized, "invalid_credentials", "یوزرنیم یا رمز اشتباه است")
                    }
                    withContext(Dispatchers.IO) { deps.users.touch(found.user.id) }
                    call.signedIn(deps,found.user,HttpStatusCode.OK)
                }

                post("/guest") {
                    if (call.request.headers["X-KiBord-Web"]=="1" && !call.webOrigin()) return@post call.respond(HttpStatusCode.Forbidden)
                    if (!deps.guestLimiter.allow("guest:" + call.clientIp())) return@post call.fail(HttpStatusCode.TooManyRequests, "rate_limited", "تلاش‌های زیاد؛ کمی بعد دوباره امتحان کن")
                    repeat(5) {
                        val tag = (1..8).map { "abcdefghijklmnopqrstuvwxyz0123456789"[guestRandom.nextInt(36)] }.joinToString("")
                        val user = withContext(Dispatchers.IO) {
                            deps.users.create("guest_$tag", "مهمان ${guestRandom.nextInt(9000) + 1000}", null, isGuest = true)
                        }
                        if (user != null) return@post call.signedIn(deps,user,HttpStatusCode.Created)
                    }
                    call.fail(HttpStatusCode.InternalServerError, "internal", "ساخت حساب مهمان انجام نشد")
                }
            }

            authenticate("auth") {
                avatarRoutes(deps)
                bankSuggestions(deps)
                post("/identity") {
                    val id=UUID.fromString(call.principal<JWTPrincipal>()!!.subject)
                    if(!deps.moves.allow(id.toString()))return@post call.respond(HttpStatusCode.TooManyRequests)
                    val player=withContext(Dispatchers.IO){deps.users.findById(id)}
                        ?: return@post call.respond(HttpStatusCode.Unauthorized)
                    if(deps.arena?.allowed(id)==false)return@post call.respond(HttpStatusCode.Forbidden)
                    val action=call.receive<IdentityAction>()
                    val result=try{identityRooms.act(player,action)}catch(_:IllegalArgumentException){
                        return@post call.fail(HttpStatusCode.Conflict,"room","اتاق یا مرحله تغییر کرده. کد میز رو بررسی کن.")
                    }
                    call.response.headers.append("Cache-Control","private, no-store")
                    call.respond(result)
                }
                post("/me/recovery") {
                    val id=UUID.fromString(call.principal<JWTPrincipal>()!!.subject)
                    if(!deps.authLimiter.allow("recovery:$id"))return@post call.respond(HttpStatusCode.TooManyRequests)
                    val users=deps.users as? PgUserRepository ?: return@post call.respond(HttpStatusCode.NotFound)
                    val req=call.receive<RecoveryRequest>()
                    val name=call.principal<JWTPrincipal>()!!.payload.getClaim("un").asString()
                    val account=withContext(Dispatchers.IO){users.findByUsername(name)}
                    val stored=account?.passwordHash ?: return@post call.respond(HttpStatusCode.Forbidden)
                    if(account.user.id!=id || !withContext(Dispatchers.Default){PasswordHasher.verify(req.password,stored)})
                        return@post call.fail(HttpStatusCode.Forbidden,"invalid","رمز فعلی درست نیست")
                    val code=java.util.HexFormat.of().formatHex(ByteArray(16).also(guestRandom::nextBytes))
                    if(!withContext(Dispatchers.IO){users.prepareRecovery(account.user,recoveryDigest(code))})
                        return@post call.respond(HttpStatusCode.Conflict)
                    call.response.header("Cache-Control","no-store")
                    call.respond(RecoveryResult(code))
                }
                get("/me") {
                    val id = UUID.fromString(call.principal<JWTPrincipal>()!!.subject)
                    val user = withContext(Dispatchers.IO) { deps.users.findById(id) }
                        ?: return@get call.fail(HttpStatusCode.Unauthorized, "unauthorized", "حساب پیدا نشد")
                    call.respond(user.toDto())
                }
            }
        }

        deps.arena?.let { arena ->
            webSocket("/ws/v2") {
                val web = call.request.queryParameters["client"]=="web"
                val token = if(web) {
                    if(call.webOrigin()) call.browserToken() else null
                } else call.request.headers["Authorization"]?.removePrefix("Bearer ")?.trim()
                val user = deps.validUser(token)
                if (user == null) {
                    close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "unauthorized"))
                    return@webSocket
                }
                val processId=(if(web) call.request.queryParameters["process"] else call.request.headers["X-KiBord-Process"])?.let {
                    runCatching { java.util.UUID.fromString(it) }.getOrNull()
                }
                val browserCards = web && call.request.queryParameters["cards"]=="1"
                val c = ArenaService.Client(user,processId=processId, webCardsEnabled=browserCards,
                    webPartyEnabled=web && call.request.queryParameters["party"]=="1",
                    webBoardsEnabled=web && call.request.queryParameters["boards"]=="1",
                    generation=(if(web) call.request.queryParameters["generation"] else call.request.headers["X-KiBord-Generation"])?.toLongOrNull() ?: 0L,
                    web=web,
                    extendedCards = browserCards || call.request.headers["X-KiBord-Cards"] == "2",
                    extraUno = browserCards || call.request.headers["X-KiBord-Uno"] == "2",
                    variantsEnabled = web || call.request.headers["X-KiBord-Variants"] == "1",
                    fineVotes = browserCards || call.request.headers["X-KiBord-Fine"] == "1",
                    modernCards = browserCards || call.request.headers["X-KiBord-Modern"] == "1",
                    draftEnabled = browserCards || call.request.headers["X-KiBord-Draft"] == "1")
                val handle = deps.connections.add(user.id,this)
                val writer = launch {
                    for (state in c.out) {
                        send(Frame.Text(ArenaWire.encode(state)))
                        if (state.terminal) {
                            close(CloseReason(CloseReason.Codes.NORMAL,"closed"))
                            break
                        }
                    }
                }
                try {
                    withContext(Dispatchers.IO) { arena.open(c) }
                    for (frame in incoming) {
                        if (frame !is Frame.Text) continue
                        val cmd = runCatching { ArenaWire.command(frame.readText()) }.getOrNull()
                        if (cmd==null || !deps.moves.allow(user.id.toString()) ||
                            (cmd.op == com.navidabbasian.kibord.protocol.Op.DELETE && !deps.deleteLimiter.allow(user.id.toString()))) {
                            close(CloseReason(CloseReason.Codes.VIOLATED_POLICY,"invalid_request"))
                            break
                        }
                        withContext(Dispatchers.IO) { arena.command(c,cmd) }
                    }
                } finally {
                    writer.cancel()
                    deps.connections.remove(handle)
                    withContext(NonCancellable + Dispatchers.IO) { arena.close(c) }
                }
            }
        }

        // Keep the existing hello/ping handshake. Only dooz.open claims a seat.
        webSocket("/ws/v1") {
            val token = call.request.headers["Authorization"]?.removePrefix("Bearer ")?.trim()
                ?: call.request.queryParameters["token"]
            val user = deps.validUser(token)?.takeUnless { withContext(Dispatchers.IO) { deps.arena?.allowed(it.id)==false } }
            if (user == null) {
                close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "unauthorized"))
                return@webSocket
            }
            val handle = deps.connections.add(user.id, this)
            val seat = DoozService.Seat(user)
            var opened = false
            val writer = launch {
                for (state in seat.updates) {
                    send(Frame.Text(DoozWire.state(state)))
                    if (state.error == "replaced") close(CloseReason(CloseReason.Codes.NORMAL, "replaced"))
                }
            }
            try {
                send(Frame.Text("""{"type":"hello","dooz":1,"userId":"${user.id}","username":"${user.username}"}"""))
                for (frame in incoming) {
                    if (frame !is Frame.Text) continue
                    if (!deps.moves.allow(user.id.toString())) {
                        close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "slow_down"))
                        break
                    }
                    val text = frame.readText()
                    if (text == "ping") {
                        send(Frame.Text("pong"))
                        continue
                    }
                    val request = runCatching { DoozWire.readRequest(text) }.getOrNull()
                    if (!opened && request != DoozRequest.Open) {
                        close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "open_required"))
                        break
                    }
                    withContext(Dispatchers.IO) {
                        if (opened) deps.dooz.command(seat, request)
                        else {
                            deps.dooz.open(seat)
                            opened = true
                        }
                    }
                }
            } finally {
                writer.cancel()
                deps.connections.remove(handle)
                withContext(NonCancellable + Dispatchers.IO) { deps.dooz.close(seat) }
            }
        }
    }
}
