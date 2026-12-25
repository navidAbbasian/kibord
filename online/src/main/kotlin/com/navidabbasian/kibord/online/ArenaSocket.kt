package com.navidabbasian.kibord.online

import com.navidabbasian.kibord.protocol.*
import kotlinx.coroutines.channels.Channel
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.Closeable
import java.util.concurrent.TimeUnit

internal class ArenaSocket(token: String, url: String = "${Endpoints.socket}/ws/v2") : Closeable {
    private val inbox = Channel<ArenaState>(Channel.BUFFERED)
    private var last: GameView? = null
    @Volatile private var sent: String? = null
    private val socket = http.newWebSocket(
        Request.Builder().url(url)
            .header("X-KiBord-Process",processId)
            .header("X-KiBord-Generation",generation.incrementAndGet().toString())
            .header("X-KiBord-Draft","1").header("X-KiBord-Cards","2").header("X-KiBord-Variants","1").header("X-KiBord-Uno","2").header("X-KiBord-Modern","1").header("X-KiBord-Fine","1").header("Authorization","Bearer $token").build(),
        object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket,text: String) {
                val state = runCatching { ArenaWire.state(text) }.getOrNull()
                    ?: return fail("نسخهٔ برنامه با سرور سازگار نیست.")
                val match = state.match
                val old = last?.takeIf { it.id==match?.id }
                val proof = match?.scene?.proof
                if (proof != null && proof!=old?.scene?.proof) {
                    val prior = old?.scene?.commitment ?: proof.commitment
                    val expected = if (old?.seat == old?.turn) sent else null
                    val count = if (match.game==GameKind.BACKGAMMON) 2 else 1
                    if (proof.dice.size!=count || !FairRoll.verify(prior,proof,expected)) {
                        return fail("تاس تأیید نشد. برای بررسی دوباره به لابی برگرد.")
                    }
                    sent = null
                }
                last=match
                if (!inbox.trySend(state).isSuccess) inbox.close()
            }
            override fun onFailure(webSocket: WebSocket,t: Throwable,response: Response?) {
                if (response?.code==404) fail("سرور هنوز برای این نسخه آماده نیست.") else inbox.close()
            }
            override fun onClosing(webSocket: WebSocket,code: Int,reason: String) {
                webSocket.close(1000,null)
                if (reason=="unauthorized") fail("نشست تموم شده. دوباره وارد شو.") else inbox.close()
            }
        },
    )
    private fun fail(reason: String) {
        inbox.trySend(ArenaState(note=reason,terminal=true))
        inbox.close()
    }

    suspend fun receive() = inbox.receiveCatching().getOrNull()
    fun send(cmd: Command): Boolean {
        val message = if (cmd.op==Op.PLAY && cmd.value=="roll") {
            val nonce = FairRoll.nonce()
            sent = nonce
            cmd.copy(target=nonce)
        } else cmd
        return socket.send(ArenaWire.encode(message))
    }

    override fun close() {
        inbox.close()
        socket.close(1000,null)
    }

    private companion object {
        // Ephemeral ordering for overlapping reconnects, never an authentication credential.
        val processId=java.util.UUID.randomUUID().toString()
        val generation=java.util.concurrent.atomic.AtomicLong()
        val http by lazy {
            OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
                .connectTimeout(8,TimeUnit.SECONDS).pingInterval(4,TimeUnit.SECONDS).build()
        }
    }
}
