package com.navidabbasian.kibord.online

import com.navidabbasian.kibord.protocol.DoozRequest
import com.navidabbasian.kibord.protocol.DoozState
import com.navidabbasian.kibord.protocol.DoozWire
import kotlinx.coroutines.channels.Channel
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.Closeable
import java.util.concurrent.TimeUnit

/** Each connection gets its own inbox. No command, including a move, is replayed on reconnect. */
internal class DoozSocket(token: String, url: String = "wss://play.filamid.ir/ws/v1") : Closeable {
    private val inbox = Channel<DoozState>(Channel.BUFFERED)
    private val listener = object : WebSocketListener() {
        private var greeted = false

        override fun onMessage(webSocket: WebSocket, text: String) {
            try {
                if (!greeted) {
                    val hello = Json.parseToJsonElement(text).jsonObject
                    if (hello["type"]?.jsonPrimitive?.content != "hello" ||
                        hello["dooz"]?.jsonPrimitive?.content != "1") {
                        return stop("unsupported")
                    }
                    greeted = true
                    if (!webSocket.send(DoozWire.request(DoozRequest.Open))) stop()
                    return
                }
                if (!inbox.trySend(DoozWire.readState(text)).isSuccess) stop()
            } catch (_: IllegalArgumentException) {
                stop("unsupported")
            }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            stop(if (response?.code == 401) "unauthorized" else null)
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(1000, null)
            stop(reason.takeIf { it == "replaced" || it == "unauthorized" })
        }
    }

    private val socket = http.newWebSocket(
        Request.Builder().url(url).header("Authorization", "Bearer $token").build(), listener
    )

    suspend fun receive() = inbox.receiveCatching().getOrNull()
    fun send(request: DoozRequest) = socket.send(DoozWire.request(request))

    private fun stop(reason: String? = null) {
        if (reason != null) inbox.trySend(DoozState(error = reason))
        inbox.close()
    }

    override fun close() {
        stop()
        socket.close(1000, null)
    }

    private companion object {
        val http by lazy {
            OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
                .connectTimeout(8, TimeUnit.SECONDS).pingInterval(4, TimeUnit.SECONDS).build()
        }
    }
}
