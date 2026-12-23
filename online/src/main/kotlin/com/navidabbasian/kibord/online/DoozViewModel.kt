package com.navidabbasian.kibord.online

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.navidabbasian.kibord.protocol.DoozRequest
import com.navidabbasian.kibord.protocol.DoozState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class DoozUi(
    val data: DoozState = DoozState(),
    val connected: Boolean = false,
    val pending: Boolean = false,
    val stopped: String? = null,
) {
    val ready get() = connected && !pending
}

class DoozViewModel internal constructor(private val connect: () -> DoozSocket?) : ViewModel() {
    private val current = MutableStateFlow(DoozUi())
    val state = current.asStateFlow()
    private var connection: DoozSocket? = null
    private var job: Job? = null

    fun start() {
        if (job?.isActive == true) return
        current.value = current.value.copy(stopped = null)
        job = viewModelScope.launch {
            var backoff = 750L
            while (isActive) {
                val socket = connect() ?: return@launch
                connection = socket
                try {
                    var snapshot = withTimeoutOrNull(12_000) { socket.receive() }
                    while (snapshot != null) {
                        val terminal = when (snapshot.error) {
                            "unauthorized" -> "مهلت ورود تموم شده. به حساب برگرد و دوباره وارد شو."
                            "unsupported" -> "این نسخهٔ سرور با دوز آنلاین سازگار نیست."
                            "replaced" -> "بازی با این حساب روی دستگاه دیگه باز شده."
                            else -> null
                        }
                        if (terminal != null) {
                            current.value = DoozUi(stopped = terminal)
                            return@launch
                        }
                        current.value = DoozUi(snapshot, connected = true)
                        backoff = 750L
                        snapshot = socket.receive()
                    }
                } finally {
                    socket.close()
                    if (connection === socket) {
                        connection = null
                        current.value = current.value.copy(connected = false, pending = false)
                    }
                }
                delay(backoff)
                backoff = minOf(backoff * 2, 4_000)
            }
        }
    }

    fun send(request: DoozRequest) {
        val ui = current.value
        if (!ui.ready) return
        if (connection?.send(request) == true) current.value = ui.copy(pending = true)
        else connection?.close()
    }

    fun stop() {
        job?.cancel()
        connection?.close()
        connection = null
        current.value = current.value.copy(connected = false, pending = false)
    }

    fun leave() {
        stop()
        current.value = DoozUi()
    }

    override fun onCleared() = leave()
}
