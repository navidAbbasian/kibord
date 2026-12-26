package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.*
import io.ktor.http.*
import io.ktor.server.application.ApplicationCall
import io.ktor.server.http.content.staticResources
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val publicOrigin = "https://play.filamid.ir"
private val localArena = System.getenv("KIBORD_LOCAL_ARENA") == "true"

internal fun ApplicationCall.webOrigin(): Boolean {
    val origin = request.headers["Origin"] ?: return false
    if (!localArena) return origin == publicOrigin
    val host = request.headers[HttpHeaders.Host] ?: return false
    return host.matches(Regex("(127[.]0[.]0[.]1|localhost):[0-9]+")) && origin == "http://$host"
}

private fun ApplicationCall.cookieName() = if (localArena) "kb-local" else "__Host-kibord"
internal fun ApplicationCall.browserToken() = request.cookies[cookieName()]

private fun ApplicationCall.sessionCookie(value:String, seconds:Long) {
    val secure = if (localArena) "" else "; Secure"
    response.header("Set-Cookie", "${cookieName()}=$value; Path=/; Max-Age=$seconds; HttpOnly; SameSite=Lax$secure")
    response.header("Cache-Control","no-store")
}

internal suspend fun RoutingCall.signedIn(deps:Deps,user:User,status:HttpStatusCode) {
    val jwt=deps.jwt.issue(user)
    if(request.headers["X-KiBord-Web"]=="1") {
        if(!webOrigin()) return respond(HttpStatusCode.Forbidden)
        sessionCookie(jwt,deps.config.tokenDays*86400)
        respond(status,user.toDto())
    } else respond(status,AuthResponse(jwt,user.toDto()))
}

internal val webCards = setOf(GameKind.UNO, GameKind.HOKM, GameKind.SHELEM,
    GameKind.KHAJ, GameKind.HAFT, GameKind.JARIME)

@kotlinx.serialization.Serializable
private data class WebMode(
    val game: GameKind, val title: String, val size: Int, val variant: GameVariant,
    val label: String, val hint: String, val goals: List<Int>, val defaultGoal: Int,
    val teams: Boolean, val preferred: Boolean, val party: Boolean,
)

internal val webBoards = setOf(GameKind.BACKGAMMON, GameKind.LUDO)

private val webModes = (webCards + webBoards + GameKind.DOOZ + GameKind.entries.filter { it.party }).flatMap { game ->
    game.sizes.flatMap { size ->
        game.variants.filter { it.fits(size) }.map { variant ->
            WebMode(game, game.title, size, variant, game.variantTitle(variant,size),
                variant.hint, game.goals(size), game.defaultGoal(size), game.hasTeams(size,variant),
                size == game.defaultSeats && variant == GameVariant.DEFAULT, game.party)
        }
    }
}

internal fun Route.webApp(deps:Deps) {
    get("/api/v1/web/modes") { call.respond(webModes) }
    get("/") { call.respondRedirect("/play/") }
    get("/api/v1/web/avatars/{key}") {
        val id=call.browserToken()?.let(deps.jwt::userIdOf)
            ?: return@get call.respond(HttpStatusCode.Unauthorized)
        val key=call.parameters["key"].orEmpty()
        val jpeg=if (Avatar.isPhoto(key)) withContext(Dispatchers.IO) {
            if (deps.users.findById(id)==null) null else deps.users.photo(key)
        } else null
        if (jpeg==null) return@get call.respond(HttpStatusCode.NotFound)
        call.response.header(HttpHeaders.CacheControl,"private, no-store")
        call.response.header("Cross-Origin-Resource-Policy","same-origin")
        call.respondBytes(jpeg,ContentType.Image.JPEG)
    }
    get("/api/v1/web/session") {
        call.response.header("Cache-Control","no-store")
        val id=call.browserToken()?.let(deps.jwt::userIdOf)
        val user=id?.let { withContext(Dispatchers.IO) { deps.users.findById(it) } }
        if(user==null) call.respond(HttpStatusCode.NoContent) else call.respond(user.toDto())
    }
    post("/api/v1/web/logout") {
        if(!call.webOrigin() || call.request.headers["X-KiBord-Web"]!="1") return@post call.respond(HttpStatusCode.Forbidden)
        call.sessionCookie("",0)
        call.respond(HttpStatusCode.NoContent)
    }
    staticResources("/play","web") {
        modify { _,call ->
            call.response.header("Cache-Control","no-cache")
            call.response.header("Content-Security-Policy","default-src 'self'; connect-src 'self' wss://play.filamid.ir; img-src 'self' blob:; media-src 'self' blob:; object-src 'none'; base-uri 'none'; frame-ancestors 'none'; form-action 'self'")
            call.response.header("Referrer-Policy","same-origin")
            call.response.header("X-Content-Type-Options","nosniff")
        }
    }
}
