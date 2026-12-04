package com.navidabbasian.kibord.server

import java.util.concurrent.ConcurrentHashMap

/** محدودکننده‌ی ساده‌ی پنجره‌ی لغزان در حافظه — جلوی حدس رمز و ساخت انبوه حساب را می‌گیرد. */
class RateLimiter(private val limit: Int, private val windowMs: Long, private val now: () -> Long = System::currentTimeMillis) {
    private val hits = ConcurrentHashMap<String, ArrayDeque<Long>>()

    fun allow(key: String): Boolean {
        val t = now()
        val q = hits.computeIfAbsent(key) { ArrayDeque() }
        synchronized(q) {
            while (q.isNotEmpty() && t - q.first() >= windowMs) q.removeFirst()
            if (q.size >= limit) return false
            q.addLast(t)
        }
        if (hits.size > 10_000) hits.entries.removeIf { synchronized(it.value) { it.value.isEmpty() || t - it.value.last() >= windowMs } }
        return true
    }
}
