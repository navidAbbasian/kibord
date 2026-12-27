package com.navidabbasian.kibord.server

import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.close
import io.ktor.websocket.CloseReason
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** فهرست اتصال‌های زنده — پایه‌ی حضور (presence) و فرستادن پیام به یک بازیکن. */
class ConnectionRegistry {
    class Handle(val userId: UUID, val session: WebSocketSession)

    private val all = ConcurrentHashMap.newKeySet<Handle>()

    fun add(userId: UUID, session: WebSocketSession): Handle = Handle(userId, session).also(all::add)
    fun remove(handle: Handle) { all.remove(handle) }
    suspend fun revoke(userId:UUID) {
        all.filter { it.userId==userId }.forEach {
            runCatching { it.session.close(CloseReason(CloseReason.Codes.VIOLATED_POLICY,"unauthorized")) }
        }
    }
    fun count(): Int = all.size
    fun isOnline(userId: UUID): Boolean = all.any { it.userId == userId }
}
