package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.Avatar
import io.ktor.http.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.UUID
import javax.imageio.ImageIO
import javax.imageio.stream.MemoryCacheImageInputStream
import javax.imageio.stream.MemoryCacheImageOutputStream

/** Read only a bounded square JPEG, then re-encode pixels without EXIF, comments or original bytes. */
internal fun sanitizePortrait(bytes: ByteArray): ByteArray? {
    if (bytes.isEmpty() || bytes.size > Avatar.MAX_BYTES) return null
    val reader = ImageIO.getImageReadersByFormatName("JPEG").next()
    try {
        val image = MemoryCacheImageInputStream(bytes.inputStream()).use {
            reader.setInput(it, true, true)
            if (reader.getWidth(0) != Avatar.SIZE || reader.getHeight(0) != Avatar.SIZE) return null
            val pixels = reader.read(0)
            val rgb = BufferedImage(Avatar.SIZE,Avatar.SIZE,BufferedImage.TYPE_INT_RGB)
            val graphics = rgb.createGraphics()
            try { graphics.drawImage(pixels,0,0,null) } finally { graphics.dispose() }
            rgb
        }
        val output = ByteArrayOutputStream()
        MemoryCacheImageOutputStream(output).use { if (!ImageIO.write(image,"jpeg",it)) return null }
        return output.toByteArray().takeIf { it.size in 1..Avatar.MAX_BYTES }
    } catch (_: IOException) {
        return null
    } catch (_: IllegalArgumentException) {
        return null
    } finally { reader.dispose() }
}

internal fun Route.avatarRoutes(deps: Deps) {
    post("/me/avatar/{selection}") {
        val id = UUID.fromString(call.principal<JWTPrincipal>()!!.subject)
        val choice = call.parameters["selection"].orEmpty()
        if (!deps.avatarLimiter.allow(id.toString()))
            return@post call.fail(HttpStatusCode.TooManyRequests,"rate_limited","کمی بعد دوباره امتحان کن.")
        if (withContext(Dispatchers.IO) { deps.users.findById(id) } == null)
            return@post call.fail(HttpStatusCode.Unauthorized,"unauthorized","حساب پیدا نشد.")
        val jpeg = if (choice=="photo") {
            if (!call.request.contentType().match(ContentType.Image.JPEG))
                return@post call.fail(HttpStatusCode.UnsupportedMediaType,"bad_photo","نوع عکس معتبر نیست.")
            val bytes = withContext(Dispatchers.IO) {
                call.receiveStream().use { it.readNBytes(Avatar.MAX_BYTES+1) }
            }
            if (bytes.size>Avatar.MAX_BYTES)
                return@post call.fail(HttpStatusCode.PayloadTooLarge,"bad_photo","حجم عکس زیاده.")
            withContext(Dispatchers.Default) { sanitizePortrait(bytes) }
                ?: return@post call.fail(HttpStatusCode.BadRequest,"bad_photo","عکس معتبر نیست.")
        } else null
        val key = when (choice) {
            "photo" -> UUID.randomUUID().toString()
            "default" -> ""
            in Avatar.presets -> choice
            else -> return@post call.fail(HttpStatusCode.BadRequest,"bad_avatar","آواتار پیدا نشد.")
        }
        val user = withContext(Dispatchers.IO) {
            if (deps.arena!=null) deps.arena.setAvatar(id,key,jpeg) else deps.users.changeAvatar(id,key,jpeg)
        } ?: return@post call.fail(HttpStatusCode.Forbidden,"unavailable","حساب در دسترس نیست.")
        call.respond(user.toDto())
    }

    get("/avatars/{key}") {
        val key = call.parameters["key"].orEmpty()
        val id = UUID.fromString(call.principal<JWTPrincipal>()!!.subject)
        val jpeg = if (Avatar.isPhoto(key)) withContext(Dispatchers.IO) {
            if (deps.users.findById(id)==null) null else deps.users.photo(key)
        } else null
        if (jpeg == null) return@get call.respond(HttpStatusCode.NotFound)
        call.response.header(HttpHeaders.CacheControl,"private, no-store")
        call.respondBytes(jpeg,ContentType.Image.JPEG)
    }
}
