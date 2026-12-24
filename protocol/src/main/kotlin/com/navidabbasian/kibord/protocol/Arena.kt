package com.navidabbasian.kibord.protocol

import com.navidabbasian.kibord.core.cards.Card
import com.navidabbasian.kibord.core.cards.Suit
import com.navidabbasian.kibord.games.hokm.engine.HokmPhase
import com.navidabbasian.kibord.games.hokm.engine.TrickCard
import com.navidabbasian.kibord.games.khaj.KhajView
import com.navidabbasian.kibord.games.uno.engine.UnoCard
import com.navidabbasian.kibord.games.backgammon.engine.BgMatch
import com.navidabbasian.kibord.games.backgammon.engine.BgState
import com.navidabbasian.kibord.games.ludo.engine.LudoState
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.security.SecureRandom

@Serializable
enum class GameKind(val title: String, val seats: IntRange, private val teams: Boolean = false, val party: Boolean = false) {
    DOOZ("دوز", 2..2), BACKGAMMON("تخته‌نرد", 2..2), LUDO("منچ", 2..4), UNO("اونو", 2..4),
    HOKM("حکم", 2..4, true), SHELEM("شلم", 4..4, true),
    NAMES("اسم‌فامیل", 2..8, party = true), MAFIA("مافیا", 5..10, party = true),
    SPY("جاسوس", 3..10, party = true), INFILTRATOR("نفوذی", 3..10, party = true),
    KHAJ("۷ خاج", 2..2);

    val defaultSeats get() = if (this == HOKM) 4 else seats.first
    fun hasTeams(size: Int) = teams && size == 4
    fun requiresExtendedCards(size: Int) = this == KHAJ || (this == HOKM && size != 4)
}

@Serializable enum class Op {
    OPEN, QUEUE, HOST, JOIN, CANCEL, FILL, PLAY, RESIGN, LEAVE, AGAIN, RANK, FRIEND, ACCEPT, REMOVE, BLOCK,
    UNBLOCK, INVITE, DECLINE, QUICK, REPORT, DAILY, BUY, WEAR, SEARCH, DELETE
}

@Serializable data class Command(
    val op: Op, val game: GameKind = GameKind.DOOZ, val size: Int = game.defaultSeats, val ranked: Boolean = false,
    val id: String = "", val seq: Int = 0, val value: String = "", val target: String = "",
    val lifetime: Boolean = false, val friends: Boolean = false, val overall: Boolean = false,
)

@Serializable data class Choice(val key: String, val label: String, val from: Int? = null, val to: Int? = null)
@Serializable data class RollProof(val commitment: String, val reveal: String, val nonce: String, val dice: List<Int>)

object FairRoll {
    private val source = SecureRandom()
    private fun ByteArray.hex() = joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }
    fun nonce() = ByteArray(24).also(source::nextBytes).hex()
    private fun digest(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
    fun commit(secret: String) = digest(secret).hex()
    fun reveal(secret: String, nonce: String, count: Int): RollProof {
        require(nonce.matches(Regex("[a-f0-9]{48}")) && count in 1..2)
        val dice = mutableListOf<Int>()
        var i = 0
        while (dice.size < count) {
            for (b in digest("kibord-roll-v1|$secret|$nonce|${i++}")) {
                val n = b.toInt() and 255
                if (n < 252) dice += 1 + n % 6
                if (dice.size == count) break
            }
        }
        return RollProof(commit(secret), secret, nonce, dice)
    }

    fun verify(expected: String, proof: RollProof, sent: String? = null): Boolean = runCatching {
        require(sent == null || sent == proof.nonce)
        proof.commitment == expected && proof == reveal(proof.reveal, proof.nonce, proof.dice.size)
    }.getOrDefault(false)
}

/** All indices inside this projection are local to the current hand. A duel keeps the original seat ids. */
@Serializable data class HokmView(
    val seats: List<Int>, val counts: List<Int>, val phase: HokmPhase,
    val hakem: Int, val trump: Suit?, val tricks: List<Int>, val scores: List<Int>,
    val quotas: List<Int>, val debts: List<Int>, val balances: List<Int>,
    val trick: List<TrickCard>, val previous: List<TrickCard>, val giving: Boolean,
)

/** The two board games have no secret pieces. Card engines never cross this boundary. */
@Serializable data class Scene(
    val text: String, val moves: List<Choice> = emptyList(), val hand: List<String> = emptyList(),
    val table: List<String> = emptyList(), val inputs: List<String> = emptyList(),
    val dooz: String? = null, val bg: BgState? = null, val cube: BgMatch? = null, val ludo: LudoState? = null,
    val cards: List<Card> = emptyList(), val colors: List<UnoCard> = emptyList(),
    val played: List<Card> = emptyList(), val top: UnoCard? = null,
    val commitment: String? = null, val proof: RollProof? = null,
    val hokm: HokmView? = null, val khaj: KhajView? = null,
)
@Serializable data class Person(val username: String, val name: String, val status: String = "", val frame: String = "")
@Serializable data class QueueView(
    val game: GameKind, val size: Int, val ranked: Boolean, val elapsed: Int, val ready: Int, val window: Int,
    val room: String = "", val host: Boolean = false, val fill: Boolean = false, val players: List<String> = emptyList(),
)
@Serializable data class Finish(
    val winners: List<Int>, val reason: String, val delta: Int?, val coins: Int, val requested: List<Int>,
    val replay: Boolean,
)
@Serializable data class GameView(
    val id: String, val game: GameKind, val ranked: Boolean, val players: List<Person>, val seat: Int, val turn: Int,
    val seq: Int, val seconds: Int, val scene: Scene, val paused: String? = null,
    val chat: List<String> = emptyList(), val result: Finish? = null,
)
@Serializable data class Mission(val title: String, val done: Int, val goal: Int, val reward: Int)
@Serializable data class Wallet(
    val coins: Int = 0, val claimed: Boolean = false, val streak: Int = 0,
    val items: List<String> = emptyList(), val wearing: String = "", val missions: List<Mission> = emptyList(),
    val played: Int = 0, val won: Int = 0,
)
@Serializable data class Invite(val host: String, val code: String, val game: GameKind)
@Serializable data class Contacts(
    val friends: List<Person> = emptyList(), val requests: List<Person> = emptyList(),
    val blocked: List<Person> = emptyList(), val outgoing: List<String> = emptyList(),
)
@Serializable data class Standings(
    val game: GameKind, val lifetime: Boolean, val friends: Boolean, val overall: Boolean, val table: DoozTable,
)
@Serializable data class ArenaState(
    val wallet: Wallet = Wallet(), val ratings: Map<GameKind, DoozScore> = emptyMap(),
    val queue: QueueView? = null, val match: GameView? = null, val standings: Standings? = null,
    val contacts: Contacts = Contacts(), val invitations: List<Invite> = emptyList(),
    val found: Person? = null, val note: String? = null, val terminal: Boolean = false,
    /** Servers predating two- and three-player Hokm omit this field. */
    val extendedCards: Boolean = false,
)

object ArenaWire {
    val phrases = listOf("سلام! 👋", "آفرین!", "بازی خوبی بود", "دوباره؟", "خوش گذشت!", "👏", "😄", "🤝")
    val reasons = listOf("نام نامناسب", "رفتار آزاردهنده", "تبانی", "تقلب", "ترک عمدی")
    val frames = mapOf("🌿" to 25, "🎯" to 50, "🦊" to 75, "⚡" to 120, "👑" to 200)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    fun encode(command: Command) = json.encodeToString(Command.serializer(), command)
    fun encode(state: ArenaState) = json.encodeToString(ArenaState.serializer(), state)
    fun command(text: String) = json.decodeFromString(Command.serializer(), text)
    fun state(text: String) = json.decodeFromString(ArenaState.serializer(), text)
}
