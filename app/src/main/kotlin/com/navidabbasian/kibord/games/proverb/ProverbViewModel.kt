package com.navidabbasian.kibord.games.proverb

import android.app.Application
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.navidabbasian.kibord.core.content.ContentBank
import com.navidabbasian.kibord.core.settings.GamePrefs
import com.navidabbasian.kibord.core.content.PlayedContentStore
import com.navidabbasian.kibord.core.session.SessionStore
import com.navidabbasian.kibord.core.util.toPersianDigits
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// ================= مدل =================

/** یک ضرب‌المثل کامل — سر بازی با نسبت ۳۵ تا ۴۵ درصد بریده می‌شود */
@Serializable
data class ProverbCard(
    val text: String = "",
)

/** کارت آماده‌ی نمایش: بخش خواندنیِ گوینده و ادامه‌ای که تیم باید کامل کند */
@Serializable
data class PvShown(
    val start: String,
    val end: String,
    val full: String,
)

private val PROVERB_WHITESPACE = Regex("\\s+")

/**
 * مثل را به «بخش خواندنی» (۳۵ تا ۴۵ درصد اول) و «ادامه‌ی تیم» می‌شکند؛ دست‌کم یک کلمه
 * خوانده می‌شود و دست‌کم یک کلمه برای تیم می‌ماند. مثلِ کمتر از دو کلمه شکستنی نیست.
 */
fun splitProverb(card: ProverbCard, random: kotlin.random.Random = kotlin.random.Random.Default): PvShown {
    val words = card.text.trim().split(PROVERB_WHITESPACE)
    require(words.size >= 2) { "مثل باید دست‌کم دو کلمه داشته باشد" }
    val fraction = listOf(0.35, 0.40, 0.45).random(random)
    val show = kotlin.math.round(words.size * fraction).toInt().coerceIn(1, words.size - 1)
    return PvShown(
        start = words.take(show).joinToString(" "),
        end = words.drop(show).joinToString(" "),
        full = card.text,
    )
}

@Serializable
sealed class PvPhase {
    @Serializable data object TeamNames : PvPhase()
    @Serializable data object Settings : PvPhase()
    @Serializable data class TurnReady(val team: Int) : PvPhase()
    @Serializable data object Turn : PvPhase()
    @Serializable data class TurnEnd(val team: Int, val correct: Int, val missed: Int) : PvPhase()
    @Serializable data object Winner : PvPhase()
}

@Serializable
data class PvUiState(
    val phase: PvPhase = PvPhase.TeamNames,
    val paused: Boolean = false,
    val teamNames: List<String> = List(2) { "" },
    val scores: List<Int> = List(2) { 0 },
    val turnSeconds: Int = 60,
    val totalRounds: Int = 3,
    val roundIndex: Int = 1,
    val currentTeam: Int = 0,
    val secondsLeft: Int = 0,
    val currentCard: PvShown? = null,
    val turnCorrect: Int = 0,
    val turnMissed: Int = 0,
) {
    fun teamDisplayName(index: Int): String =
        teamNames.getOrNull(index)?.ifBlank { "تیم ${(index + 1).toPersianDigits()}" }
            ?: "تیم ${(index + 1).toPersianDigits()}"
}

enum class PvSoundEvent { TICK, TICK_WARNING, TIME_UP, CORRECT, MISS, GAME_OVER }

// ================= موتور =================

/**
 * ضرب‌المثل نصفه: گوینده نیمه‌ی اول را می‌خواند و تیمش باید ادامه را کامل کند.
 * درست ۱+، نشد بدون امتیاز (جواب اعلام می‌شود و کارت بعدی می‌آید).
 */
class ProverbViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(PvUiState())
    val uiState: StateFlow<PvUiState> = _uiState.asStateFlow()

    private val _soundEvents = MutableSharedFlow<PvSoundEvent>(extraBufferCapacity = 16)
    val soundEvents: SharedFlow<PvSoundEvent> = _soundEvents.asSharedFlow()

    private val json = Json { ignoreUnknownKeys = true }
    private val playedStore = PlayedContentStore(application)
    private var allCards: List<ProverbCard> = emptyList()
    private var deck: ArrayDeque<ProverbCard> = ArrayDeque()
    private var tickerJob: Job? = null

    init {
        // بانک مثل‌ها یک‌بار بار می‌شود (پیش از بازیابی نشست تا دسته قابل بازسازی باشد)
        // اگر کشِ دانلودی فرمت قدیمی داشته باشد نتیجه خالی می‌شود؛
        // آن‌وقت بانکِ داخل خود اپ ملاک است تا بازی هرگز بی‌کارت نماند
        allCards = decodeCards(ContentBank.open(application, "proverbs.json"))
        if (allCards.isEmpty()) {
            allCards = decodeCards(
                try {
                    application.assets.open("proverbs.json").bufferedReader().use { it.readText() }
                } catch (_: Exception) {
                    ""
                }
            )
        }
        // اگر نشستی از اجرای پیش از مرگ پروسه مانده، بازی از همان‌جا ادامه می‌یابد
        if (!restoreSession()) {
            val names = GamePrefs.getNames(application, "proverb_names")
            _uiState.update {
                it.copy(
                    teamNames = List(2) { i -> names.getOrElse(i) { "" } },
                    turnSeconds = GamePrefs.getInt(application, "proverb_seconds", 60),
                    totalRounds = GamePrefs.getInt(application, "proverb_rounds", 3),
                )
            }
        }
    }

    // ---- مقاوم‌سازی در برابر مرگ پروسه ----

    /** آیا این فاز ارزش ذخیره‌شدن دارد؟ فقط وسطِ بازیِ واقعی */
    private fun PvUiState.isResumable(): Boolean = phase is PvPhase.TurnReady ||
        phase == PvPhase.Turn || phase is PvPhase.TurnEnd

    /** ذخیره‌ی وضعیت هنگام رفتن به پس‌زمینه (از ریشه صدا زده می‌شود) */
    /** پس از خروج عمدی به خانه دیگر ذخیره نمی‌کنیم تا نشستِ پاک‌شده دوباره برنگردد */
    private var leaving = false

    fun persistSession() {
        if (leaving) return
        val s = _uiState.value
        if (s.isResumable()) {
            try {
                SessionStore.save(getApplication(), KEY, json.encodeToString(PvUiState.serializer(), s))
            } catch (_: Exception) {
            }
        } else {
            SessionStore.clear(getApplication(), KEY)
        }
    }

    private fun restoreSession(): Boolean {
        val raw = SessionStore.load(getApplication(), KEY) ?: return false
        val saved = try {
            json.decodeFromString(PvUiState.serializer(), raw)
        } catch (_: Exception) {
            SessionStore.clear(getApplication(), KEY)
            return false
        }
        if (!saved.isResumable()) {
            SessionStore.clear(getApplication(), KEY)
            return false
        }
        // دسته‌ی کارت‌ها گذرا است؛ کارتِ جاری در وضعیت هست و بقیه از بانک تازه می‌آیند
        deck = ArrayDeque(prepareDeck())
        _uiState.value = saved
        if (saved.phase == PvPhase.Turn) startTicker()
        return true
    }

    private fun clearSession() = SessionStore.clear(getApplication(), KEY)

    private fun decodeCards(text: String): List<ProverbCard> = try {
        json.decodeFromString<List<ProverbCard>>(text)
    } catch (_: Exception) {
        emptyList()
    }.filter { it.text.trim().split(WHITESPACE).size >= 3 }

    private fun emit(e: PvSoundEvent) = _soundEvents.tryEmit(e)

    /** دسته‌ی بُرخورده‌ی مثل‌های بازی‌نشده؛ با اتمام بانک، سابقه ریست می‌شود */
    private fun prepareDeck(): List<ProverbCard> {
        val played = playedStore.played(PLAYED_KEY)
        var fresh = allCards.filter { it.text !in played }
        if (fresh.isEmpty()) {
            playedStore.clear(PLAYED_KEY)
            fresh = allCards
        }
        return fresh.shuffled()
    }

    /** گوینده فقط ۳۵ تا ۴۵ درصد اول مثل را می‌خواند؛ باقی‌اش با تیم است */
    private fun splitCard(card: ProverbCard): PvShown = splitProverb(card)

    // ---- راه‌اندازی ----

    fun updateTeamName(index: Int, name: String) {
        _uiState.update { s ->
            s.copy(teamNames = s.teamNames.mapIndexed { i, n -> if (i == index) name else n })
        }
    }

    fun confirmTeamNames() = _uiState.update { it.copy(phase = PvPhase.Settings) }

    fun setTurnSeconds(seconds: Int) = _uiState.update { it.copy(turnSeconds = seconds) }

    fun setTotalRounds(rounds: Int) =
        _uiState.update { it.copy(totalRounds = rounds.coerceIn(1, 10)) }

    fun startGame() {
        val s = _uiState.value
        val app = getApplication<Application>()
        GamePrefs.setNames(app, "proverb_names", s.teamNames)
        GamePrefs.setInt(app, "proverb_seconds", s.turnSeconds)
        GamePrefs.setInt(app, "proverb_rounds", s.totalRounds)
        deck = ArrayDeque(prepareDeck())
        _uiState.update {
            it.copy(
                phase = PvPhase.TurnReady(0),
                scores = List(2) { 0 },
                roundIndex = 1,
                currentTeam = 0,
            )
        }
    }

    // ---- نوبت ----

    fun startTurn() {
        val s = _uiState.value
        val team = (s.phase as? PvPhase.TurnReady)?.team ?: return
        _uiState.update {
            it.copy(
                phase = PvPhase.Turn,
                currentTeam = team,
                secondsLeft = it.turnSeconds,
                turnCorrect = 0,
                turnMissed = 0,
                currentCard = drawCard(),
            )
        }
        startTicker()
    }

    private fun drawCard(): PvShown? {
        if (deck.isEmpty()) deck = ArrayDeque(prepareDeck())
        return deck.removeFirstOrNull()?.let(::splitCard)
    }

    fun setPaused(paused: Boolean) {
        val s = _uiState.value
        if (s.phase != PvPhase.Turn) return
        if (s.paused == paused) return
        _uiState.update { it.copy(paused = paused) }
        startTicker()
    }

    private fun startTicker() {
        tickerJob?.cancel()
        if (_uiState.value.paused) return
        tickerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000)
                val s = _uiState.value
                if (s.paused || s.phase != PvPhase.Turn) break
                val left = s.secondsLeft - 1
                emit(if (left <= 5) PvSoundEvent.TICK_WARNING else PvSoundEvent.TICK)
                if (left <= 0) {
                    emit(PvSoundEvent.TIME_UP)
                    endTurn()
                    break
                }
                _uiState.update { it.copy(secondsLeft = left) }
            }
        }
    }

    /** کامل گفت: ۱+ و مثل بعدی */
    fun markCorrect() {
        val s = _uiState.value
        if (s.paused || s.phase != PvPhase.Turn) return
        emit(PvSoundEvent.CORRECT)
        s.currentCard?.let { playedStore.markPlayed(PLAYED_KEY, it.full) }
        _uiState.update {
            it.copy(
                scores = it.scores.mapIndexed { i, v -> if (i == it.currentTeam) v + 1 else v },
                turnCorrect = it.turnCorrect + 1,
                currentCard = drawCard(),
            )
        }
    }

    /** بلد نبودن: بدون امتیاز، مثل بعدی (جواب روی کارت بود) */
    fun markMissed() {
        val s = _uiState.value
        if (s.paused || s.phase != PvPhase.Turn) return
        emit(PvSoundEvent.MISS)
        s.currentCard?.let { playedStore.markPlayed(PLAYED_KEY, it.full) }
        _uiState.update {
            it.copy(turnMissed = it.turnMissed + 1, currentCard = drawCard())
        }
    }

    private fun endTurn() {
        tickerJob?.cancel()
        val s = _uiState.value
        _uiState.update {
            it.copy(phase = PvPhase.TurnEnd(s.currentTeam, s.turnCorrect, s.turnMissed))
        }
    }

    fun proceedAfterTurn() {
        val s = _uiState.value
        if (s.currentTeam == 0) {
            _uiState.update { it.copy(phase = PvPhase.TurnReady(1)) }
        } else if (s.roundIndex >= s.totalRounds) {
            emit(PvSoundEvent.GAME_OVER)
            clearSession()
            _uiState.update { it.copy(phase = PvPhase.Winner) }
        } else {
            _uiState.update {
                it.copy(roundIndex = it.roundIndex + 1, phase = PvPhase.TurnReady(0))
            }
        }
    }

    fun winners(): List<Int> {
        val scores = _uiState.value.scores
        val max = scores.maxOrNull() ?: return emptyList()
        return scores.withIndex().filter { it.value == max }.map { it.index }
    }

    fun playAgain() {
        tickerJob?.cancel()
        clearSession()
        val old = _uiState.value
        _uiState.value = PvUiState(
            teamNames = old.teamNames,
            turnSeconds = old.turnSeconds,
            totalRounds = old.totalRounds,
            phase = PvPhase.Settings,
        )
    }

    fun navigateBack() {
        _uiState.update { s ->
            when (s.phase) {
                PvPhase.Settings -> s.copy(phase = PvPhase.TeamNames)
                else -> s
            }
        }
    }

    /** خروج به خانه: نشست پاک می‌شود تا دفعه‌ی بعد از نو شروع شود */
    fun leaveGame() {
        leaving = true
        tickerJob?.cancel()
        clearSession()
    }

    override fun onCleared() {
        super.onCleared()
        tickerJob?.cancel()
    }

    companion object {
        const val PLAYED_KEY = "proverbs"
        private const val KEY = "session_proverb"
        private val WHITESPACE = Regex("\\s+")
    }
}

