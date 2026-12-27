package com.navidabbasian.kibord.online

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.navidabbasian.kibord.protocol.Command
import com.navidabbasian.kibord.protocol.ArenaState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class ArenaUi(
    val data: ArenaState = ArenaState(),
    val connected: Boolean = false,
    val pending: Boolean = false,
    val stopped: String? = null, val latencyMs:Long?=null,
) {
    val ready get() = connected && !pending
}

class ArenaViewModel internal constructor(private val connect: () -> ArenaSocket?) : ViewModel() {
    private val current = MutableStateFlow(ArenaUi())
    val state = current.asStateFlow()
    private var sent=0L
    private var connection: ArenaSocket? = null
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
                    while (isActive && connection===socket && snapshot != null) {
                        if (snapshot.terminal) {
                            current.value = ArenaUi(stopped = snapshot.note ?: "اتصال پایان یافت.")
                            return@launch
                        }
                        val elapsed=if(sent!=0L && snapshot.echo==sent){
                            val ms=(System.nanoTime()-sent)/1000000
                            sent=0L
                            ms.coerceAtLeast(0)
                        } else current.value.latencyMs
                        current.value = ArenaUi(snapshot, connected = true,latencyMs=elapsed)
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

    fun send(request: Command) {
        val ui = current.value
        if (!ui.ready) return
        sent=System.nanoTime()
        if (connection?.send(request.copy(stamp=sent)) == true) current.value = ui.copy(pending = true)
        else connection?.close()
    }

    fun reconnect() {
        stop()
        start()
    }

    fun stop() {
        job?.cancel()
        connection?.close()
        connection = null
        current.value = current.value.copy(connected = false, pending = false)
    }

    fun leave() {
        stop()
        current.value = ArenaUi()
    }

    override fun onCleared() = leave()
}
