package com.navidabbasian.kibord.games.forehead

import android.app.Application
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.navidabbasian.kibord.core.analytics.Analytics
import com.navidabbasian.kibord.core.content.ContentBank
import com.navidabbasian.kibord.core.session.SessionStore
import com.navidabbasian.kibord.core.settings.GamePrefs
import com.navidabbasian.kibord.core.content.PlayedContentStore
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

@Serializable
internal data class FhWord(val text: String)

@Serializable
internal data class FhCategory(
    val id: String,
    val name: String,
    val emoji: String = "🎲",
    val words: List<FhWord> = emptyList(),
)

@Serializable
sealed class FhPhase {
    /** انتخاب دو یا سه تیم با حباب */
    @Serializable data object TeamCount : FhPhase()
    @Serializable data object TeamNames : FhPhase()
    @Serializable data object Category : FhPhase()
    @Serializable data object Ready : FhPhase()
    @Serializable data object Play : FhPhase()
    @Serializable data object Result : FhPhase()
    @Serializable data object Winner : FhPhase()
}

@Serializable
data class FhUiState(
    val phase: FhPhase = FhPhase.TeamCount,
    /** دو یا سه تیم */
    val teamCount: Int = 2,
    val teamNames: List<String> = List(2) { "" },
    /** نوبت کدام تیم است */
    val currentTeam: Int = 0,
    val totalScores: List<Int> = List(2) { 0 },
    /** راند جاری از ۱ — هر راند یک نوبت برای هر تیم */
    val roundIndex: Int = 1,
    val totalRounds: Int = 3,
    val categories: List<Pair<String, String>> = emptyList(), // (نام، ایموجی)
    val selectedCategory: String = "",
    val turnSeconds: Int = 60,
    val secondsLeft: Int = 0,
    val currentWord: String = "",
    val correctWords: List<String> = emptyList(),
    val passedWords: List<String> = emptyList(),
    /** جمع دستکاری داورانه‌ی امتیازِ همین نوبت در بخش بررسی */
    val turnBonus: Int = 0,
) {
    fun teamDisplayName(index: Int): String =
        teamNames.getOrNull(index)?.ifBlank { "تیم ${(index + 1).toPersianDigits()}" }
            ?: "تیم ${(index + 1).toPersianDigits()}"

    /** امتیاز نهایی این نوبت پس از بررسی جمع */
    val turnScore: Int get() = correctWords.size + turnBonus
}

enum class FhSoundEvent { TICK, TICK_WARNING, TIME_UP, CORRECT, PASS }

// ================= موتور =================

/**
 * حدس روی پیشونی: گوشی افقی روی پیشونی، بقیه توضیح می‌دهند.
 * خم به جلو = درست، خم به عقب = رد؛ لمس نیمه‌های صفحه هم کار می‌کند.
 */
class ForeheadViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(FhUiState())
    val uiState: StateFlow<FhUiState> = _uiState.asStateFlow()

    private val _soundEvents = MutableSharedFlow<FhSoundEvent>(extraBufferCapacity = 16)
    val soundEvents: SharedFlow<FhSoundEvent> = _soundEvents.asSharedFlow()

    private val json = Json { ignoreUnknownKeys = true }
    private val playedStore = PlayedContentStore(application)
    private var bank: List<FhCategory> = emptyList()
    private var deck: ArrayDeque<String> = ArrayDeque()
    private var tickerJob: Job? = null

    // ---- حسگر حرکت: گوشی افقی روی پیشونی، صفحه رو به جمع ----
    // خم به جلو → صفحه رو به زمین → محور z منفی = درست
    // خم به عقب → صفحه رو به آسمان → محور z مثبت = رد
    private val sensorManager =
        application.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private var lastGestureAt = 0L
    private var neutral = true
    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (_uiState.value.phase != FhPhase.Play) return
            val z = event.values.getOrNull(2) ?: return
            val now = SystemClock.elapsedRealtime()
            when {
                neutral && z < -7f && now - lastGestureAt > 800 -> {
                    lastGestureAt = now; neutral = false
                    markCorrect()
                }
                neutral && z > 7f && now - lastGestureAt > 800 -> {
                    lastGestureAt = now; neutral = false
                    markPass()
                }
                kotlin.math.abs(z) < 4f -> neutral = true
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    init {
        // بانک کلمات پیش از بازیابی نشست لازم است تا دسته‌ی جاری بازسازی شود
        bank = try {
            json.decodeFromString<List<FhCategory>>(ContentBank.open(application, "forehead.json"))
        } catch (_: Exception) {
            emptyList()
        }.filter { it.words.isNotEmpty() }
        // اگر نشستی از اجرای پیش از مرگ پروسه مانده، بازی از همان‌جا ادامه می‌یابد
        if (!restoreSession()) {
            val count = GamePrefs.getInt(application, "forehead_teams", 2).coerceIn(2, 3)
            val names = GamePrefs.getNames(application, "forehead_names")
            _uiState.update {
                it.copy(
                    teamCount = count,
                    teamNames = List(count) { i -> names.getOrElse(i) { "" } },
                    totalScores = List(count) { 0 },
                    turnSeconds = GamePrefs.getInt(application, "forehead_seconds", 60),
                    totalRounds = GamePrefs.getInt(application, "forehead_rounds", 3),
                )
            }
            _uiState.update { s -> s.copy(categories = bank.map { it.name to it.emoji }) }
        }
    }

    // ---- مقاوم‌سازی در برابر مرگ پروسه ----

    /** آیا این فاز ارزش ذخیره‌شدن دارد؟ فقط وسطِ بازیِ واقعی */
    private fun FhUiState.isResumable(): Boolean =
        phase == FhPhase.Ready || phase == FhPhase.Play || phase == FhPhase.Result

    /** ذخیره‌ی وضعیت هنگام رفتن به پس‌زمینه (از ریشه صدا زده می‌شود) */
    /** پس از خروج عمدی به خانه دیگر ذخیره نمی‌کنیم تا نشستِ پاک‌شده دوباره برنگردد */
    private var leaving = false

    fun persistSession() {
        if (leaving) return
        val s = _uiState.value
        if (s.isResumable()) {
            try {
                SessionStore.save(getApplication(), SESSION_KEY, json.encodeToString(FhUiState.serializer(), s))
            } catch (_: Exception) {
            }
        } else {
            SessionStore.clear(getApplication(), SESSION_KEY)
        }
    }

    private fun restoreSession(): Boolean {
        val raw = SessionStore.load(getApplication(), SESSION_KEY) ?: return false
        val saved = try {
            json.decodeFromString(FhUiState.serializer(), raw)
        } catch (_: Exception) {
            SessionStore.clear(getApplication(), SESSION_KEY)
            return false
        }
        if (!saved.isResumable()) {
            SessionStore.clear(getApplication(), SESSION_KEY)
            return false
        }
        // دسته‌ی کلمات گذرا است؛ کلمه‌ی جاری در وضعیت هست و بقیه از بانک تازه می‌آیند
        bank.firstOrNull { it.name == saved.selectedCategory }?.let { cat ->
            val played = playedStore.played("$KEY:${cat.id}")
            val used = (saved.correctWords + saved.passedWords + saved.currentWord).toSet()
            val fresh = cat.words.map { it.text }.filter { it !in played && it !in used }
            deck = ArrayDeque(fresh.shuffled())
        }
        _uiState.value = saved
        // اگر در حال شمارش بودیم، تایمر و حسگر از نو راه می‌افتند تا نوبت کامل ادامه یابد
        if (saved.phase == FhPhase.Play) {
            neutral = true
            sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sensor ->
                sensorManager.registerListener(sensorListener, sensor, SensorManager.SENSOR_DELAY_GAME)
            }
            startTicker()
        }
        return true
    }

    private fun clearSession() = SessionStore.clear(getApplication(), SESSION_KEY)

    private fun emit(e: FhSoundEvent) = _soundEvents.tryEmit(e)

    // ---- راه‌اندازی بازیکن‌ها ----

    /** انتخاب دو یا سه تیم — اسم‌های قبلی حفظ می‌شوند و می‌رویم سراغ اسم‌ها */
    fun setTeamCount(count: Int) {
        val c = count.coerceIn(2, 3)
        _uiState.update { s ->
            s.copy(
                teamCount = c,
                teamNames = List(c) { i -> s.teamNames.getOrElse(i) { "" } },
                totalScores = List(c) { 0 },
                phase = FhPhase.TeamNames,
            )
        }
    }

    fun updateTeamName(index: Int, name: String) {
        _uiState.update { s ->
            s.copy(teamNames = s.teamNames.mapIndexed { i, n -> if (i == index) name else n })
        }
    }

    fun confirmTeams() {
        val s = _uiState.value
        val app = getApplication<Application>()
        GamePrefs.setInt(app, "forehead_teams", s.teamCount)
        GamePrefs.setNames(app, "forehead_names", s.teamNames)
        GamePrefs.setInt(app, "forehead_rounds", s.totalRounds)
        _uiState.update { it.copy(phase = FhPhase.Category, currentTeam = 0, roundIndex = 1) }
    }

    fun selectCategory(name: String) {
        _uiState.update { it.copy(selectedCategory = name, phase = FhPhase.Ready) }
    }

    fun setTurnSeconds(seconds: Int) = _uiState.update { it.copy(turnSeconds = seconds) }

    fun setTotalRounds(rounds: Int) =
        _uiState.update { it.copy(totalRounds = rounds.coerceIn(1, 10)) }

    // ---- نوبت ----

    fun startTurn() {
        val cat = bank.firstOrNull { it.name == _uiState.value.selectedCategory } ?: return
        // کلمات بازی‌نشده؛ بعد از دور کامل، سابقه‌ی همان دسته ریست می‌شود
        val key = "$KEY:${cat.id}"
        val played = playedStore.played(key)
        var fresh = cat.words.map { it.text }.filter { it !in played }
        if (fresh.size < 5) {
            playedStore.clear(key)
            fresh = cat.words.map { it.text }
        }
        GamePrefs.setInt(getApplication(), "forehead_seconds", _uiState.value.turnSeconds)
        _uiState.value.let { s ->
            // فقط اولین نوبتِ بازی = لحظه‌ی شروع واقعی با تنظیمات نهایی
            if (s.roundIndex == 1 && s.currentTeam == 0) {
                Analytics.gameSetup(
                    "teams" to s.teamCount,
                    "rounds" to s.totalRounds,
                    "timer_s" to s.turnSeconds,
                    "category" to s.selectedCategory,
                )
            }
        }
        deck = ArrayDeque(fresh.shuffled())
        neutral = true
        _uiState.update {
            it.copy(
                phase = FhPhase.Play,
                secondsLeft = it.turnSeconds,
                correctWords = emptyList(),
                passedWords = emptyList(),
                turnBonus = 0,
                currentWord = deck.removeFirstOrNull() ?: "",
            )
        }
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sensor ->
            sensorManager.registerListener(sensorListener, sensor, SensorManager.SENSOR_DELAY_GAME)
        }
        startTicker()
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000)
                val s = _uiState.value
                if (s.phase != FhPhase.Play) break
                val left = s.secondsLeft - 1
                emit(if (left <= 5) FhSoundEvent.TICK_WARNING else FhSoundEvent.TICK)
                if (left <= 0) {
                    emit(FhSoundEvent.TIME_UP)
                    endTurn()
                    break
                }
                _uiState.update { it.copy(secondsLeft = left) }
            }
        }
    }

    fun markCorrect() {
        val s = _uiState.value
        if (s.phase != FhPhase.Play || s.currentWord.isBlank()) return
        emit(FhSoundEvent.CORRECT)
        bank.firstOrNull { it.name == s.selectedCategory }?.let { cat ->
            playedStore.markPlayed("$KEY:${cat.id}", s.currentWord)
        }
        _uiState.update {
            it.copy(
                correctWords = it.correctWords + it.currentWord,
                currentWord = deck.removeFirstOrNull() ?: "",
            )
        }
        if (_uiState.value.currentWord.isBlank()) endTurn()
    }

    fun markPass() {
        val s = _uiState.value
        if (s.phase != FhPhase.Play || s.currentWord.isBlank()) return
        emit(FhSoundEvent.PASS)
        _uiState.update {
            it.copy(
                passedWords = it.passedWords + it.currentWord,
                currentWord = deck.removeFirstOrNull() ?: "",
            )
        }
        if (_uiState.value.currentWord.isBlank()) endTurn()
    }

    private fun endTurn() {
        tickerJob?.cancel()
        sensorManager?.unregisterListener(sensorListener)
        _uiState.update { it.copy(phase = FhPhase.Result) }
    }

    // ---- بررسی و ثبت امتیاز ----

    /** بررسی امتیاز نوبت: جمع می‌تواند حکم نهایی را کم و زیاد کند */
    fun adjustTurnScore(delta: Int) {
        if (_uiState.value.phase != FhPhase.Result) return
        _uiState.update { it.copy(turnBonus = it.turnBonus + delta) }
    }

    /** ثبت امتیاز نوبت؛ تیم بعد، راند بعد یا اعلام خودکار برنده */
    fun confirmTurn(changeCategory: Boolean) {
        val s = _uiState.value
        if (s.phase != FhPhase.Result) return
        val lastTeamOfRound = s.currentTeam == s.teamCount - 1
        val gameOver = lastTeamOfRound && s.roundIndex >= s.totalRounds
        if (gameOver) clearSession()
        _uiState.update {
            it.copy(
                totalScores = it.totalScores.mapIndexed { i, v ->
                    if (i == it.currentTeam) v + it.turnScore else v
                },
                currentTeam = if (gameOver) it.currentTeam else (it.currentTeam + 1) % it.teamCount,
                roundIndex = if (!gameOver && lastTeamOfRound) it.roundIndex + 1 else it.roundIndex,
                phase = when {
                    gameOver -> FhPhase.Winner
                    changeCategory -> FhPhase.Category
                    else -> FhPhase.Ready
                },
            )
        }
    }

    fun winners(): List<Int> {
        val scores = _uiState.value.totalScores
        val max = scores.maxOrNull() ?: return emptyList()
        return scores.withIndex().filter { it.value == max }.map { it.index }
    }

    fun playAgain() {
        tickerJob?.cancel()
        clearSession()
        _uiState.update {
            it.copy(
                totalScores = List(it.teamCount) { 0 },
                currentTeam = 0,
                roundIndex = 1,
                phase = FhPhase.Category,
            )
        }
    }

    /** خروج به خانه: نشست پاک می‌شود تا دفعه‌ی بعد از نو شروع شود */
    fun leaveGame() {
        leaving = true
        tickerJob?.cancel()
        sensorManager?.unregisterListener(sensorListener)
        clearSession()
    }

    fun navigateBack() {
        _uiState.update { s ->
            when (s.phase) {
                FhPhase.TeamNames -> s.copy(phase = FhPhase.TeamCount)
                FhPhase.Ready -> s.copy(phase = FhPhase.Category)
                else -> s
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        tickerJob?.cancel()
        sensorManager?.unregisterListener(sensorListener)
    }

    companion object {
        const val KEY = "forehead"
        private const val SESSION_KEY = "session_forehead"
    }
}


