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

    internal fun sync(user:UUID,bank:Bank,input:PersonalBank):PersonalBank? = ds?.tx {
        var items=input.items
        var revision=input.revision
        if(items!=null && input.base!=null){
            val current=rows("select revision,payload::text from personal_banks where owner=? and game=? for update",user,bank.game) {
                it.getInt(1) to Json.decodeFromString<List<BankItem>>(it.getString(2))
            }.singleOrNull()
            if(current!=null && revision!=current.first){
                val base=input.base.orEmpty().associateBy { it.key() }
                val ours=items.associateBy { it.key() }
                val theirs=current.second.associateBy { it.key() }
                val merged=mutableListOf<BankItem>()
                for(key in ours.keys+theirs.keys){
                    val item=when {
                        ours[key]==theirs[key] || theirs[key]==base[key] -> ours[key]
                        ours[key]==base[key] -> theirs[key]
                        else -> return@tx null
                    }
                    if(item!=null)merged.add(item)
                }
                if(merged.size>1000)return@tx null
                items=merged
                revision=current.first
            }
        }
        if(items!=null) {
            val payload=Json.encodeToString(items)
            val changed=if(revision==0)
                write("insert into personal_banks(owner,game,revision,payload) values(?,?,1,?::jsonb) on conflict do nothing",user,bank.game,payload)
            else write("update personal_banks set payload=?::jsonb,revision=revision+1 where owner=? and game=? and revision=?",payload,user,bank.game,revision)
            if(changed!=1)return@tx null
        }
        rows("select revision,payload::text from personal_banks where owner=? and game=?",user,bank.game) {
            PersonalBank(bank.game,it.getInt(1),Json.decodeFromString<List<BankItem>>(it.getString(2)))
        }.singleOrNull() ?: PersonalBank(bank.game,0,emptyList())
    }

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
    post("/content/personal") {
        call.response.header(HttpHeaders.CacheControl,"private, no-store")
        val id=UUID.fromString(call.principal<JWTPrincipal>()!!.subject)
        if(!deps.contentLimiter.allow("private:$id"))return@post call.respond(HttpStatusCode.TooManyRequests)
        if(!call.request.contentType().match(ContentType.Application.Json))return@post call.respond(HttpStatusCode.UnsupportedMediaType)
        if(withContext(Dispatchers.IO){deps.users.findById(id)}?.isGuest!=false)return@post call.respond(HttpStatusCode.Forbidden)
        val raw=withContext(Dispatchers.IO){call.receiveStream().use { it.readNBytes(524289) }}
        if(raw.size>524288)return@post call.respond(HttpStatusCode.PayloadTooLarge)
        val input=try { Json.decodeFromString<PersonalBank>(raw.decodeToString()) }
            catch(_:IllegalArgumentException){return@post call.respond(HttpStatusCode.BadRequest)}
        val bank=Bank.entries.find { it.game==input.game } ?: return@post call.respond(HttpStatusCode.BadRequest)
        input.items?.let { items ->
            if(items.size>1000 || items.any { bank.error(it)!=null } || items.distinctBy { it.key() }.size!=items.size)
                return@post call.respond(HttpStatusCode.BadRequest,ErrorResponse("واژهٔ تکراری یا نامعتبر یا بیش از هزار مورد","invalid"))
        }
        val result=withContext(Dispatchers.IO){deps.library.sync(id,bank,input)}
            ?:return@post call.respond(HttpStatusCode.Conflict,ErrorResponse("نسخهٔ حساب تغییر کرده. اول نسخهٔ حساب رو دریافت کن.","conflict"))
        call.respond(result)
    }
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
