package com.navidabbasian.kibord.protocol

import com.navidabbasian.kibord.core.cards.Card
import com.navidabbasian.kibord.core.cards.Suit
import com.navidabbasian.kibord.games.hokm.engine.HokmPhase
import com.navidabbasian.kibord.games.hokm.engine.MordabadiRules
import com.navidabbasian.kibord.games.shelem.engine.ShelemRules
import com.navidabbasian.kibord.games.uno.engine.UnoRules
import com.navidabbasian.kibord.games.uno.engine.UnoMode
import com.navidabbasian.kibord.games.hokm.engine.TrickCard
import com.navidabbasian.kibord.games.khaj.KhajView
import com.navidabbasian.kibord.games.uno.engine.UnoCard
import com.navidabbasian.kibord.games.uno.engine.UnoPenalty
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
    KHAJ("۷ خاج (۴ برگ)", 2..4, true),
    HAFT("هفت خبیث",2..6), JARIME("جریمه",2..10);

    val traditional get() = this==HAFT || this==JARIME

    val variants get() = GameVariant.entries.filter { it == GameVariant.DEFAULT || it.game == this }

    fun goals(size: Int) = when (this) {
        DOOZ -> listOf(1,3,5)
        BACKGAMMON -> listOf(1,3,5,7)
        HOKM -> if (size==3) MordabadiRules.DEBT_LIMITS else listOf(3,5,7)
        SHELEM -> ShelemRules.TARGETS
        UNO -> UnoRules.TARGETS
        JARIME -> listOf(0,1,2,3,4)
        else -> listOf(0)
    }
    fun defaultGoal(size: Int) = when (this) {
        DOOZ -> 1
        BACKGAMMON -> 3
        HOKM -> if (size==3) 17 else 3
        SHELEM -> 500
        else -> 0
    }

    val sizes get() = if (this == KHAJ) listOf(2,4) else seats.toList()
    val defaultSeats get() = if (this == HOKM) 4 else seats.first
    fun hasTeams(size: Int,variant:GameVariant=GameVariant.DEFAULT) = (teams || (this==UNO && variant==GameVariant.RELAY)) && size == 4
    fun requiresExtendedCards(size: Int) = this == KHAJ || (this == HOKM && size != 4)
}

/** Default selections keep the previous wire format and can share queues with earlier clients. */
@Serializable
enum class GameVariant(val game: GameKind?, val title: String, val hint: String) {
    DEFAULT(null, "", ""),
    SAFE_START(GameKind.LUDO, "شروع امن", "زدن مهره روی خانه‌های شروع ممنوعه. سه شش پیاپی نوبت رو می‌سوزونه."),
    UNLIMITED_SIX(GameKind.LUDO, "شش آزاد", "با سه شش پیاپی نوبتت نمی‌سوزه. خونه‌های شروع امن نیستن."),
    SAFE_UNLIMITED(GameKind.LUDO, "امن و آزاد", "خونه‌های شروع امن هستن و با سه شش پیاپی نوبتت نمی‌سوزه."),
    DUTCH(GameKind.BACKGAMMON, "هلندی", "با ۱۵ مهره بیرون از تخته شروع کن. اول همهٔ مهره‌ها رو وارد کن."),
    HYPER(GameKind.BACKGAMMON, "هایپرگامون", "بازی سریع با سه مهره برای هر نفر."),
    IRANI(GameKind.BACKGAMMON, "ایرانی", "دست به مهره، بدون کوبه و با قانون زدن در خانه."),
    SEVEN_ZERO(GameKind.UNO, "هفت‌صفر", "با ۷ دستت رو عوض کن. با ۰ دست‌ها یک نفر می‌چرخن."),
    NO_BONUS(GameKind.SHELEM, "بدون پاداش", "گرفتن همهٔ برگ‌ها به‌تنهایی امتیاز رو دو برابر نمی‌کنه."),
    MERCILESS(GameKind.UNO, "بی‌رحم", "با کارت جریمهٔ هم‌نوع، جریمه رو به نفر بعدی منتقل کن."),
    DRAW_UNTIL(GameKind.UNO, UnoMode.DRAW_UNTIL.title, UnoMode.DRAW_UNTIL.hint),
    FORCED_PLAY(GameKind.UNO, UnoMode.FORCED_PLAY.title, UnoMode.FORCED_PLAY.hint),
    MIXED_STACK(GameKind.UNO, UnoMode.MIXED_STACK.title, UnoMode.MIXED_STACK.hint),
    ECLIPSE(GameKind.UNO,UnoMode.ECLIPSE.title,UnoMode.ECLIPSE.hint),
    SPARK(GameKind.UNO,UnoMode.SPARK.title,UnoMode.SPARK.hint),
    RELAY(GameKind.UNO,UnoMode.RELAY.title,UnoMode.RELAY.hint),
    DOUBLE_FINE(GameKind.JARIME,"دو کارت","از هر نفر تا دو کارت جریمه بگیر."),
    TRIPLE_FINE(GameKind.JARIME,"سه کارت","از هر نفر تا سه کارت جریمه بگیر.");

    val advanced get()=this==ECLIPSE || this==SPARK || this==RELAY
    fun fits(size:Int)=this!=RELAY || size==4
}

val GameVariant.needsNewUnoRules: Boolean
    get() = this == GameVariant.DRAW_UNTIL || this == GameVariant.FORCED_PLAY || this == GameVariant.MIXED_STACK

fun GameKind.variantTitle(variant: GameVariant, size: Int): String = when {
    variant != GameVariant.DEFAULT -> variant.title
    this == GameKind.JARIME -> "یک کارت"
    this == GameKind.BACKGAMMON -> "استاندارد"
    this == GameKind.UNO || this == GameKind.LUDO -> "کلاسیک"
    this == GameKind.KHAJ -> if (size == 4) "تیمی" else "دونفره"
    this == GameKind.SHELEM -> "با پاداش"
    this == GameKind.HOKM -> when(size) { 2 -> "دونفره"; 3 -> "مردابادی"; else -> "تیمی" }
    else -> ""
}

fun GameKind.tableTitle(variant: GameVariant, size: Int) =
    title + variantTitle(variant, size).let { if (it.isEmpty()) "" else " · $it" }

@Serializable enum class Op {
    OPEN, QUEUE, HOST, JOIN, CANCEL, FILL, PLAY, RESIGN, LEAVE, AGAIN, RANK, FRIEND, ACCEPT, REMOVE, BLOCK,
    UNBLOCK, INVITE, DECLINE, QUICK, REPORT, DAILY, BUY, WEAR, SEARCH, DELETE, PARTNER, GROUP, CONTROL, CUP, PRIVACY, WATCH, REMATCH
}

@Serializable data class Command(
    val op: Op, val game: GameKind = GameKind.DOOZ, val size: Int = game.defaultSeats, val ranked: Boolean = false,
    val id: String = "", val seq: Int = 0, val value: String = "", val target: String = "",
    val lifetime: Boolean = false, val friends: Boolean = false, val overall: Boolean = false,
    val variant: GameVariant = GameVariant.DEFAULT, val goal: Int = game.defaultGoal(size),
    val listed:Boolean = false, val turnSeconds:Int=30, val stamp:Long=0,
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

@Serializable data class ShelemView(
    val declarer: Int?, val contract: Int, val live: List<Int>, val tricks: List<Int>,
    val history: List<com.navidabbasian.kibord.games.shelem.engine.HandResult> = emptyList(),
)

@Serializable data class HokmReport(
    val number: Int, val result: com.navidabbasian.kibord.games.hokm.engine.HandResult,
    val seats: List<Int>, val totals: List<Int>,
)

@Serializable data class SwapView(val collector: Int, val debtor: Int, val gave: Card?, val took: Card?)
@Serializable data class DraftView(val left: Int, val first: Card? = null, val picked: Int? = null,
    val second: Boolean = false, val received: Card? = null)
@Serializable data class HokmView(
    val seats: List<Int>, val counts: List<Int>, val phase: HokmPhase,
    val hakem: Int, val trump: Suit?, val tricks: List<Int>, val scores: List<Int>,
    val quotas: List<Int>, val debts: List<Int>, val balances: List<Int>,
    val trick: List<TrickCard>, val previous: List<TrickCard>, val giving: Boolean,
    val draft: DraftView? = null, val exchange: SwapView? = null,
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
    val pendingDraw: Int = 0, val unoScores: List<Int> = emptyList(), val unoRound: Int = 1,
    val shelem: ShelemView? = null, val hokmReport: HokmReport? = null,
    val trickWinner: Int? = null, val unoGain: List<Int> = emptyList(), val transition: String = "",
    val unoPenalty: UnoPenalty? = null,
    val seven: com.navidabbasian.kibord.core.cards.SevenFace? = null,
    val fineTable: com.navidabbasian.kibord.core.cards.PenaltyFace? = null,
    val ability: String = "",
)
@Serializable data class Person(val username: String, val name: String, val status: String = "", val frame: String = "", val avatar: String = "", val felt:String = "", val back:String = "", val duelWins:Int = 0, val duelLosses:Int = 0, val grouped:Boolean = false,val trim:String="",val winx:String="")
@Serializable data class QueueView(
    val game: GameKind, val size: Int, val ranked: Boolean, val elapsed: Int, val ready: Int, val window: Int,
    val room: String = "", val host: Boolean = false, val fill: Boolean = false, val players: List<String> = emptyList(),
    val variant: GameVariant = GameVariant.DEFAULT, val goal: Int = game.defaultGoal(size),
    val avatars: List<String> = emptyList(),
    val teamToken: String = "",
    val listed:Boolean = false, val turnSeconds:Int=30,val qr:List<String> = emptyList(), val typicalWait:Int? = null,
    val partner: Int = -1, // Index in players, or -1 for a bot.
)
@Serializable data class Finish(
    val winners: List<Int>, val reason: String, val delta: Int?, val coins: Int, val requested: List<Int>,
    val replay: Boolean, val inactive: Int? = null, val receipt:String="", val rematches:Map<String,String> = emptyMap(),val proposal:String="",
)
@Serializable data class GameView(
    val id: String, val game: GameKind, val ranked: Boolean, val players: List<Person>, val seat: Int, val turn: Int,
    val seq: Int, val seconds: Int, val scene: Scene, val paused: String? = null,
    val chat: List<String> = emptyList(), val result: Finish? = null,
    val variant: GameVariant = GameVariant.DEFAULT, val breakMillis: Int = 0,
    val goal: Int = game.defaultGoal(players.size),
    val missed: Int = 0, val automatic: Int? = null,
    val controls:Map<String,String> = emptyMap(), val holding:Boolean=false, val turnSeconds:Int=30,val appearanceSeat:Int?=null, val reactions:List<String> = emptyList(), val clocks:List<Int> = emptyList(),
)
@Serializable data class Mission(val title: String, val done: Int, val goal: Int, val reward: Int)
@Serializable data class Wallet(
    val coins: Int = 0, val claimed: Boolean = false, val streak: Int = 0,
    val items: List<String> = emptyList(), val wearing: String = "", val missions: List<Mission> = emptyList(),
    val played: Int = 0, val won: Int = 0, val felt:String = "", val back:String = "",
    val weeklyPlayed:Int = 0, val weeklyWins:Int = 0, val xp:Int = 0, val highlights:List<String> = emptyList(),val trim:String="", val rare:String="",val clap:String="",val deco:String="",val winx:String="",
)
@Serializable data class Invite(val host: String, val code: String, val game: GameKind,
    val variant: GameVariant = GameVariant.DEFAULT, val size: Int = game.defaultSeats, val goal: Int = game.defaultGoal(size), val avatar: String = "")
@Serializable data class Contacts(
    val friends: List<Person> = emptyList(), val requests: List<Person> = emptyList(),
    val blocked: List<Person> = emptyList(), val outgoing: List<String> = emptyList(),
    val recent:List<Person> = emptyList(), val hidden:Boolean=false,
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
    val variantsEnabled: Boolean = false,
    val teamKhaj: Boolean = false,
    val manualTeams: Boolean = false,
    val extraUno: Boolean = false,
    val modernCards:Boolean=false,
    val fineVotes:Boolean=false,
    val publicTables:List<Invite> = emptyList(),
    val latestBuild:Int=0, val releaseNotes:String="", val echo:Long=0, val watching:List<String> = emptyList(), val watchable:List<String> = emptyList(),
    val cup:List<String> = emptyList(), val cupOptions:Map<String,String> = emptyMap(),
    val openGames:Map<String,String> = emptyMap(),
)

object ArenaWire {
    val phrases = listOf("سلام! 👋", "آفرین!", "بازی خوبی بود", "دوباره؟", "خوش گذشت!", "👏", "😄", "🤝")
    val reasons = listOf("نام نامناسب", "عکس نامناسب", "رفتار آزاردهنده", "تبانی", "تقلب", "ترک عمدی")
    val extras = mapOf("rareNova" to "🐉", "clapFire" to "🔥 چه بازی‌ای!", "decoStar" to "🌟 👏 🌟", "winxGold" to "✨ 🏆 ✨")
    val skins = mapOf("rareNova" to 150,"clapFire" to 20,"decoStar" to 30,"winxGold" to 90,"feltRuby" to 85,"feltIris" to 120,"backRuby" to 40,"backIris" to 65,"feltSpring" to 95,"backSpring" to 55,"feltYalda" to 105,"backYalda" to 60,"trimAmber" to 70,"trimIce" to 70)
    fun slot(item:String) = when {
        item.take(4) in listOf("rare","clap","deco","winx") -> item.take(4)
        item.startsWith("trim") -> "trim"
        item.startsWith("felt") -> "felt"
        item.startsWith("back") -> "back"
        else -> "badge"
    }
    val frames = mapOf("🌿" to 25, "🎯" to 50, "🦊" to 75, "⚡" to 120, "👑" to 200)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    fun encode(command: Command) = json.encodeToString(Command.serializer(), command)
    fun encode(state: ArenaState) = json.encodeToString(ArenaState.serializer(), state)
    fun command(text: String) = json.decodeFromString(Command.serializer(), text)
    fun state(text: String) = json.decodeFromString(ArenaState.serializer(), text)
}
