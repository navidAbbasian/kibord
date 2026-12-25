package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.*
import io.ktor.http.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.sql.DataSource

class ContentLibrary(private val ds: DataSource? = null) {
    private val cache = ConcurrentHashMap<String,Pair<String,ByteArray>>()
    private val builtin = ConcurrentHashMap<String,ByteArray>()
    private val categories = ConcurrentHashMap<Bank,Set<String>>()
    private val memory = ConcurrentHashMap.newKeySet<String>()
    private fun bundled(name: String) = builtin.computeIfAbsent(name) {
        checkNotNull(javaClass.getResourceAsStream("/banks/$name")).use { it.readBytes() }
    }

    private fun digest(data: ByteArray) = MessageDigest.getInstance("SHA-256")
        .digest(data).joinToString("") { "%02x".format(it) }

    fun submit(user: UUID, bank: Bank, items: List<BankItem>): BankReceipt? {
        if (items.size !in 1..100 || items.any { bank.error(it)!=null } ||
            items.distinctBy { it.key() }.size != items.size) return null
        if (bank.grouped) {
            val ids = categories.computeIfAbsent(bank) { bank.categories(bundled(bank.file).decodeToString()).keys }
            for ((id,group) in items.groupBy { it.group }) {
                if (id !in ids) {
                    if (group.any { it.title.isBlank() || it.title!=group.first().title }) return null
                    if (bank==Bank.GANDEGOO && !group.map { it.level }.containsAll(listOf(20,40,60))) return null
                }
            }
        }
        val payload = Json.encodeToString(items)
        val key = digest(payload.toByteArray())
        val inserted = ds?.tx {
            write("""insert into bank_proposals(author,game,payload,fingerprint)
                values(?,?,?::jsonb,?) on conflict do nothing""",user,bank.game,payload,key) == 1
        } ?: memory.add("$user/${bank.game}/$key")
        return BankReceipt(if (inserted) "pending" else "duplicate")
    }

    fun file(name: String): Pair<String,ByteArray>? {
        val bank = Bank.entries.find { it.file==name }
        if (bank==null && name!="pantomime.json") return null
        val approved = if (bank==null) emptyList() else ds?.tx {
            rows("select payload::text from bank_proposals where game=? and status='approved' order by id",bank.game) {
                it.getString(1)
            }
        }.orEmpty()
        val signature = digest(approved.joinToString().toByteArray())
        return cache.compute(name) { _, prior ->
            if (prior!=null && prior.first.endsWith("-$signature")) prior
            else {
                val base = bundled(name)
                val data = if (approved.isEmpty() || bank==null) base else {
                    val items = approved.flatMap { Json.decodeFromString<List<BankItem>>(it) }
                    bank.merge(base.decodeToString(),items).toByteArray()
                }
                (digest(base)+"-"+signature) to data
            }
        }
    }
}

internal fun Route.bankDownloads(deps: Deps) {
    get("/content/{file}") {
        val (revision,bytes) = withContext(Dispatchers.IO) { deps.library.file(call.parameters["file"].orEmpty()) }
            ?: return@get call.respond(HttpStatusCode.NotFound)
        val tag = "\"$revision\""
        call.response.header(HttpHeaders.ETag,tag)
        call.response.header(HttpHeaders.CacheControl,"public, max-age=0, must-revalidate")
        if (call.request.headers[HttpHeaders.IfNoneMatch]==tag) return@get call.respond(HttpStatusCode.NotModified)
        call.respondBytes(bytes,ContentType.Application.Json)
    }
}

internal fun Route.bankSuggestions(deps: Deps) {
    post("/content/suggestions") {
        val user = UUID.fromString(call.principal<JWTPrincipal>()!!.subject)
        if (!deps.contentLimiter.allow(user.toString())) return@post call.respond(HttpStatusCode.TooManyRequests)
        if (!call.request.contentType().match(ContentType.Application.Json))
            return@post call.respond(HttpStatusCode.UnsupportedMediaType)
        val bytes = withContext(Dispatchers.IO) { call.receiveStream().use { it.readNBytes(65537) } }
        if (bytes.size>65536) return@post call.respond(HttpStatusCode.PayloadTooLarge)
        val input = try { Json.decodeFromString<BankProposal>(bytes.decodeToString()) }
            catch (_: IllegalArgumentException) { return@post call.respond(HttpStatusCode.BadRequest) }
        val bank = Bank.entries.find { it.game==input.game } ?: return@post call.respond(HttpStatusCode.BadRequest)
        if (withContext(Dispatchers.IO) { deps.users.findById(user) }==null)
            return@post call.respond(HttpStatusCode.Unauthorized)
        val receipt = withContext(Dispatchers.IO) { deps.library.submit(user,bank,input.items) }
            ?: return@post call.respond(HttpStatusCode.BadRequest)
        call.respond(receipt)
    }
}
