package com.navidabbasian.kibord.protocol

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Only intent travels upstream. Reopening on the same authenticated account resumes its seat. */
@Serializable
sealed interface DoozRequest {
    @Serializable @SerialName("dooz.open") data object Open : DoozRequest
    @Serializable @SerialName("dooz.queue") data class Queue(val ranked: Boolean) : DoozRequest
    @Serializable @SerialName("dooz.host") data object Host : DoozRequest
    @Serializable @SerialName("dooz.join") data class Join(val code: String) : DoozRequest
    @Serializable @SerialName("dooz.cancel") data object Cancel : DoozRequest
    @Serializable @SerialName("dooz.bot") data object Bot : DoozRequest
    @Serializable @SerialName("dooz.move") data class Move(val id: String, val seq: Int, val cell: Int) : DoozRequest
    @Serializable @SerialName("dooz.resign") data class Resign(val id: String) : DoozRequest
    @Serializable @SerialName("dooz.again") data class Again(val id: String) : DoozRequest
    @Serializable @SerialName("dooz.leave") data class Leave(val id: String) : DoozRequest
    @Serializable @SerialName("dooz.ranks") data class Ranks(val lifetime: Boolean) : DoozRequest
}

@Serializable enum class DoozEnd { LINE, DRAW, TIME, RESIGN, DISCONNECT }
@Serializable data class DoozScore(val elo: Int = 1200, val games: Int = 0)
@Serializable data class DoozRank(val name: String, val score: DoozScore, val position: Int?, val self: Boolean, val avatar: String = "")
@Serializable data class DoozTable(
    val lifetime: Boolean, val rows: List<DoozRank>, val mine: DoozRank?, val qualified: Int,
)
@Serializable data class DoozWaiting(
    val ranked: Boolean, val seconds: Int, val window: Int, val room: String? = null,
) {
    val botAvailable get() = room == null && seconds >= 30
}
@Serializable data class DoozResult(
    val reason: DoozEnd, val winner: String?, val delta: Int? = null,
    val asked: Boolean = false, val invited: Boolean = false, val canReplay: Boolean = false,
)
@Serializable data class DoozMatch(
    val id: String, val ranked: Boolean, val opponent: String, val bot: Boolean,
    val myMark: String, val turn: String, val board: String, val seq: Int, val lastCell: Int?,
    val seconds: Int, val opponentOffline: Boolean = false, val result: DoozResult? = null,
)
@Serializable data class DoozState(
    val score: DoozScore = DoozScore(), val waiting: DoozWaiting? = null,
    val match: DoozMatch? = null, val table: DoozTable? = null, val error: String? = null,
)

object DoozWire {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    fun request(value: DoozRequest) = json.encodeToString(DoozRequest.serializer(), value)
    fun readRequest(value: String) = json.decodeFromString(DoozRequest.serializer(), value)
    fun state(value: DoozState) = json.encodeToString(DoozState.serializer(), value)
    fun readState(value: String) = json.decodeFromString(DoozState.serializer(), value)
}
