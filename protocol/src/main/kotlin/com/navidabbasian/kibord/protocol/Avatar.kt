package com.navidabbasian.kibord.protocol

/** Stable keys shared by all clients. Only photo identifiers ever cross the game socket. */
object Avatar {
    const val SIZE = 256
    const val MAX_BYTES = 128 * 1024
    val presets = listOf("fox","panda","owl","cat","lion","frog","husky","duck","bear") +
        (0..4).map { "face$it" }
    private val id = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
    fun isPhoto(key: String) = id.matches(key)
}
