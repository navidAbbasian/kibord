package com.navidabbasian.kibord.games.whoami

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
import com.navidabbasian.kibord.core.net.HostKeepAlive
import com.navidabbasian.kibord.core.settings.GamePrefs
import com.navidabbasian.kibord.games.esmfamil.model.sameName
import com.navidabbasian.kibord.games.whoami.model.WA_MAX_PLAYERS
import com.navidabbasian.kibord.games.whoami.model.WA_MIN_PLAYERS
import com.navidabbasian.kibord.games.whoami.model.WA_QUESTION_CHOICES
import com.navidabbasian.kibord.games.whoami.model.WaPhase
import com.navidabbasian.kibord.games.whoami.model.WaPlayer
import com.navidabbasian.kibord.games.whoami.model.WaSnapshot
import com.navidabbasian.kibord.games.whoami.net.WaClient
import com.navidabbasian.kibord.games.whoami.net.WaDiscoveredGame
import com.navidabbasian.kibord.games.whoami.net.WaMessage
import com.navidabbasian.kibord.games.whoami.net.WaNsd
import com.navidabbasian.kibord.games.whoami.net.WaServer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// ================= وضعیت محلی =================

/** نقش این گوشی در ارتباط شبکه */
enum class WaNetRole { NONE, HOST, CLIENT }

/** صفحه‌های محلیِ قبل از ورود به جریان مشترک بازی */
enum class WaLocalScreen { ENTRY, JOIN, IN_GAME }

/** رویدادهای صوتی محلی — فقط روی گوشی خود بازیکن پخش می‌شوند */
enum class WaSoundEvent { NOD, BEEP, ROUND_START, ROUND_END, OUT }

data class WhoAmIUiState(
    val role: WaNetRole = WaNetRole.NONE,
    val localScreen: WaLocalScreen = WaLocalScreen.ENTRY,
    val myName: String = "",
    val snapshot: WaSnapshot = WaSnapshot(),
    val discovered: List<WaDiscoveredGame> = emptyList(),
    val connecting: Boolean = false,
    val connectError: String? = null,
    /** اسمی که دارم برای هدف فعلی‌ام می‌نویسم */
    val myDraft: String = "",
    val hostAddress: String = "",
    val hostPort: Int = 0,
    val lostConnection: Boolean = false,
    /** ثانیه‌ی جاری شمارش معکوس شروع راند */
    val countdownLeft: Int = 5,
) {
    val isHost: Boolean get() = role == WaNetRole.HOST
    val me: WaPlayer? get() = snapshot.player(myName)
    /** هدف‌هایی که هنوز برایشان ننوشته‌ام */
    val myPendingTargets: List<String> get() = snapshot.pendingTargetsOf(myName)
    val myTargets: List<String> get() = snapshot.targetsOf(myName)
    val iHaveGuessed: Boolean get() = snapshot.hasGuessed(myName)
    val iAmOut: Boolean get() = snapshot.isOut(myName)
    val iAmStillPlaying: Boolean get() = snapshot.stillPlaying(myName)
    /** اسمِ روی پیشانی من — نباید بخوانمش! */
    val myForeheadName: String get() = snapshot.assignmentOf(myName)
    val myQuestionsLeft: Int get() = snapshot.questionsLeftOf(myName)
    val myQuestionsUsed: Int get() = snapshot.questionsUsedOf(myName)
}

// ================= موتور =================

/**
 * من کی‌ام؟ — چندگوشی: هر کس مخفیانه برای جفتش کلمه می‌نویسد،
 * همه گوشی را روی پیشانی می‌گذارند؛ بعد از شمارش معکوس کلمه‌ها ظاهر می‌شوند.
 * هر تکان سر به جلو یک سوال است؛ سوال‌ها که تمام شود می‌بازی و
 * هر که با سوال کمتر جواب بدهد امتیاز بیشتری می‌گیرد.
 */
class WhoAmIViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(WhoAmIUiState())
    val uiState: StateFlow<WhoAmIUiState> = _uiState.asStateFlow()

    private val _soundEvents = MutableSharedFlow<WaSoundEvent>(extraBufferCapacity = 16)
    val soundEvents: SharedFlow<WaSoundEvent> = _soundEvents.asSharedFlow()

    private val nsd = WaNsd(application)
    private val keepAlive = HostKeepAlive(application)
    private var server: WaServer? = null
    private var client: WaClient? = null

    // ---- حسگر تکان سر: گوشی افقی روی پیشانی، صفحه رو به جمع ----
    // خم شدن سر به جلو → صفحه رو به زمین → محور z منفی = یک سوال
    private val sensorManager =
        application.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private var sensorActive = false
    private var lastNodAt = 0L
    private var neutral = false
    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val z = event.values.getOrNull(2) ?: return
            val now = SystemClock.elapsedRealtime()
            when {
                neutral && z < -7f && now - lastNodAt > 900 -> {
                    lastNodAt = now; neutral = false
                    onNodDetected()
                }

                kotlin.math.abs(z) < 4f -> neutral = true
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    // ================= ورود =================

    fun setMyName(name: String) {
        _uiState.update { it.copy(myName = name.take(16)) }
    }

    // ================= میزبانی =================

    fun startHosting() {
        val name = _uiState.value.myName.trim()
        if (name.isBlank()) return
        val srv = WaServer(
            scope = viewModelScope,
            onClientJoin = ::acceptJoin,
            onCommand = ::handleCommand,
            onClientDisconnected = ::handleDisconnect,
            latestState = { WaMessage.State(_uiState.value.snapshot) },
        )
        if (!srv.start()) {
            _uiState.update { it.copy(connectError = "سرور روی این گوشی راه نیفتاد") }
            return
        }
        server = srv
        keepAlive.acquire()
        nsd.register(name, srv.port)
        val app = getApplication<Application>()
        val snapshot = WaSnapshot(
            phase = WaPhase.LOBBY,
            players = listOf(WaPlayer(name = name, colorIndex = 0)),
            hostName = name,
            totalRounds = GamePrefs.getInt(app, "whoami_rounds", 3).coerceIn(1, 10),
            questionsTotal = GamePrefs.getInt(app, "whoami_questions", 10)
                .let { if (it in WA_QUESTION_CHOICES) it else 10 },
        )
        _uiState.update {
            it.copy(
                role = WaNetRole.HOST,
                localScreen = WaLocalScreen.IN_GAME,
                // اسم محلی باید دقیقاً همان اسمِ ثبت‌شده در بازی باشد
                myName = name,
                hostAddress = WaNsd.localIpAddress() ?: "",
                hostPort = srv.port,
                connectError = null,
            )
        }
        setSnapshot(snapshot)
    }

    private fun acceptJoin(name: String): String? {
        val snapshot = _uiState.value.snapshot
        val existing = snapshot.player(name)
        return when {
            name.isBlank() -> "اسم خالی است"
            existing != null && !existing.connected -> {
                mutateSnapshot { s ->
                    s.copy(players = s.players.map { if (sameName(it.name, name)) it.copy(connected = true) else it })
                }
                null
            }

            existing != null -> "این اسم الان توی بازیه — یک اسم دیگر انتخاب کن"
            snapshot.phase != WaPhase.LOBBY -> "بازی شروع شده — منتظر دست بعدی باش"
            snapshot.players.size >= WA_MAX_PLAYERS -> "ظرفیت بازی پر است"
            else -> {
                mutateSnapshot { s ->
                    s.copy(players = s.players + WaPlayer(name = name, colorIndex = s.players.size))
                }
                null
            }
        }
    }

    private fun handleDisconnect(name: String) {
        if (_uiState.value.role != WaNetRole.HOST) return
        mutateSnapshot { s ->
            s.copy(players = s.players.map { if (sameName(it.name, name)) it.copy(connected = false) else it })
        }
        maybeFinishWrite()
        maybeFinishRound()
    }

    // ================= پیوستن مهمان =================

    fun openJoinScreen() {
        if (_uiState.value.myName.isBlank()) return
        _uiState.update { it.copy(localScreen = WaLocalScreen.JOIN, discovered = emptyList(), connectError = null) }
        nsd.discover(
            onFound = { game ->
                _uiState.update { st ->
                    st.copy(discovered = st.discovered.filter { it.hostName != game.hostName } + game)
                }
            },
            onLost = { name ->
                _uiState.update { st -> st.copy(discovered = st.discovered.filter { it.hostName != name }) }
            },
        )
    }

    fun joinGame(address: String, port: Int = WaServer.BASE_PORT) {
        val name = _uiState.value.myName.trim()
        if (name.isBlank() || address.isBlank()) return
        _uiState.update { it.copy(myName = name, connecting = true, connectError = null) }
        val c = WaClient(
            scope = viewModelScope,
            onMessage = ::handleServerMessage,
            onDisconnected = {
                if (_uiState.value.role == WaNetRole.CLIENT) {
                    _uiState.update { it.copy(lostConnection = true) }
                }
            },
        )
        client = c
        c.connect(address, port, name) { error ->
            if (error != null) {
                client = null
                _uiState.update { it.copy(connecting = false, connectError = error) }
            } else {
                nsd.stopDiscovery()
                _uiState.update {
                    it.copy(
                        role = WaNetRole.CLIENT,
                        localScreen = WaLocalScreen.IN_GAME,
                        connecting = false,
                        connectError = null,
                    )
                }
            }
        }
    }

    private fun handleServerMessage(msg: WaMessage) {
        when (msg) {
            is WaMessage.State -> setSnapshot(msg.snapshot)
            else -> Unit
        }
    }

    // ================= تنظیمات میزبان در لابی =================

    /** بازی ۱۰ سوالی یا ۲۰ سوالی — فقط میزبان و فقط در لابی */
    fun setQuestionsTotal(count: Int) = hostOnly {
        if (count !in WA_QUESTION_CHOICES) return@hostOnly
        if (_uiState.value.snapshot.phase != WaPhase.LOBBY) return@hostOnly
        GamePrefs.setInt(getApplication(), "whoami_questions", count)
        mutateSnapshot { it.copy(questionsTotal = count) }
    }

    fun setTotalRounds(rounds: Int) = hostOnly {
        if (_uiState.value.snapshot.phase != WaPhase.LOBBY) return@hostOnly
        val r = rounds.coerceIn(1, 10)
        GamePrefs.setInt(getApplication(), "whoami_rounds", r)
        mutateSnapshot { it.copy(totalRounds = r) }
    }

    // ================= فرمان‌های داخل بازی =================

    fun startGame() = hostOnly {
        val s = _uiState.value.snapshot
        if (s.players.count { it.connected } < WA_MIN_PLAYERS) return@hostOnly
        Analytics.gameSetup(
            "players" to s.players.count { it.connected },
            "rounds" to s.totalRounds,
            "questions" to s.questionsTotal,
        )
        dealRound(roundIndex = 1, resetScores = true)
    }

    /**
     * قرعه‌ی راند: بازیکن‌ها روی یک حلقه‌ی بُرخورده می‌نشینند و هر کس
     * برای نفرِ بعدیِ حلقه می‌نویسد — هر نفر دقیقاً یک بار می‌نویسد و
     * دقیقاً یک کلمه می‌گیرد؛ فرد و زوج بودنِ تعداد هیچ فرقی ندارد.
     */
    private fun buildTargets(names: List<String>): Map<String, List<String>> {
        if (names.size < 2) return emptyMap()
        val ring = names.shuffled()
        val result = mutableMapOf<String, MutableList<String>>()
        ring.forEachIndexed { i, writer ->
            result.getOrPut(writer) { mutableListOf() }.add(ring[(i + 1) % ring.size])
        }
        return result
    }

    private fun dealRound(roundIndex: Int, resetScores: Boolean = false) {
        val s = _uiState.value.snapshot
        val connected = s.connectedPlayers
        if (connected.size < WA_MIN_PLAYERS) return
        val targets = buildTargets(connected.map { it.name })
        mutateSnapshot { snap ->
            snap.copy(
                phase = WaPhase.WRITE,
                roundIndex = roundIndex,
                players = if (resetScores) snap.players.map { it.copy(totalScore = 0) } else snap.players,
                targets = targets,
                assignments = emptyMap(),
                questionsUsed = emptyMap(),
                guessedOrder = emptyList(),
                outPlayers = emptyList(),
            )
        }
    }

    fun updateDraft(text: String) = _uiState.update { it.copy(myDraft = text.take(30)) }

    /** کلمه‌ی مخفی را برای هدفِ فعلی‌ام می‌فرستم */
    fun submitName() {
        val st = _uiState.value
        val text = st.myDraft.trim()
        val target = st.myPendingTargets.firstOrNull() ?: return
        if (st.snapshot.phase != WaPhase.WRITE || text.isBlank()) return
        if (st.isHost) hostReceiveName(st.myName, target, text) else client?.send(WaMessage.SubmitName(target, text))
        _uiState.update { it.copy(myDraft = "") }
    }

    /**
     * شمارش معکوس ۵ ثانیه‌ای در موتور اجرا می‌شود تا با چرخیدن صفحه از نو شروع نشود؛
     * میزبان در پایان همه را وارد بازی می‌کند.
     */
    private var countdownJob: Job? = null

    private fun startCountdown() {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            for (s in 5 downTo 1) {
                _uiState.update { it.copy(countdownLeft = s) }
                _soundEvents.tryEmit(WaSoundEvent.BEEP)
                delay(1000)
            }
            hostOnly {
                if (_uiState.value.snapshot.phase == WaPhase.COUNTDOWN) {
                    mutateSnapshot { it.copy(phase = WaPhase.PLAY) }
                }
            }
        }
    }

    /** تکان سر تشخیص داده شد — یک سوال از سهم من کم شود */
    private fun onNodDetected() {
        val st = _uiState.value
        if (st.snapshot.phase != WaPhase.PLAY || !st.iAmStillPlaying) return
        _soundEvents.tryEmit(WaSoundEvent.NOD)
        if (st.isHost) hostQuestionUsed(st.myName) else client?.send(WaMessage.QuestionUsed)
    }

    /** «جواب دادم!» — گوشی از روی پیشانی برداشته شده و دکمه لمس شده */
    fun markGuessed() {
        val st = _uiState.value
        if (st.snapshot.phase != WaPhase.PLAY || !st.iAmStillPlaying) return
        if (st.isHost) hostMarkGuessed(st.myName) else client?.send(WaMessage.Guessed)
    }

    /** میزبان: راند بعد؛ بعد از راند آخر اعلام برنده */
    fun nextRound() = hostOnly {
        val s = _uiState.value.snapshot
        if (s.phase != WaPhase.ROUND_RESULT) return@hostOnly
        if (s.roundIndex >= s.totalRounds) {
            mutateSnapshot { it.copy(phase = WaPhase.GAME_OVER) }
        } else {
            dealRound(roundIndex = s.roundIndex + 1)
        }
    }

    fun playAgain() = hostOnly {
        Analytics.gameReplay()
        mutateSnapshot { s ->
            s.copy(
                phase = WaPhase.LOBBY,
                roundIndex = 0,
                targets = emptyMap(),
                assignments = emptyMap(),
                questionsUsed = emptyMap(),
                guessedOrder = emptyList(),
                outPlayers = emptyList(),
                players = s.players.map { it.copy(totalScore = 0) },
            )
        }
    }

    fun winners(): List<WaPlayer> {
        val players = _uiState.value.snapshot.players
        val max = players.maxOfOrNull { it.totalScore } ?: return emptyList()
        return players.filter { it.totalScore == max }
    }

    // ================= منطق میزبان =================

    private fun handleCommand(playerName: String, msg: WaMessage) {
        when (msg) {
            is WaMessage.SubmitName -> hostReceiveName(playerName, msg.target, msg.text.trim())
            is WaMessage.QuestionUsed -> hostQuestionUsed(playerName)
            is WaMessage.Guessed -> hostMarkGuessed(playerName)
            else -> Unit
        }
    }

    private fun hostReceiveName(writer: String, target: String, text: String) {
        val s = _uiState.value.snapshot
        if (s.phase != WaPhase.WRITE || text.isBlank()) return
        if (s.pendingTargetsOf(writer).none { sameName(it, target) }) return
        mutateSnapshot { snap ->
            snap.copy(assignments = snap.assignments + (target to text))
        }
        maybeFinishWrite()
    }

    private fun maybeFinishWrite() {
        if (_uiState.value.role != WaNetRole.HOST) return
        val s = _uiState.value.snapshot
        if (s.phase != WaPhase.WRITE) return
        // نویسنده‌های وصل که هنوز برای هدفِ وصلی ننوشته‌اند
        val waiting = s.connectedPlayers.filter { w ->
            s.pendingTargetsOf(w.name).any { t -> s.player(t)?.connected == true }
        }
        if (waiting.isEmpty() && s.assignments.isNotEmpty()) {
            mutateSnapshot { it.copy(phase = WaPhase.COUNTDOWN) }
        }
    }

    private fun hostQuestionUsed(name: String) {
        val s = _uiState.value.snapshot
        if (s.phase != WaPhase.PLAY || !s.stillPlaying(name)) return
        val used = s.questionsUsedOf(name) + 1
        mutateSnapshot { snap ->
            snap.copy(
                questionsUsed = snap.questionsUsed.filterKeys { !sameName(it, name) } + (name to used),
                // سوال‌ها تمام شد و جواب نداد — این راند را باخت
                outPlayers = if (used >= snap.questionsTotal) snap.outPlayers + name else snap.outPlayers,
            )
        }
        maybeFinishRound()
    }

    private fun hostMarkGuessed(name: String) {
        val s = _uiState.value.snapshot
        if (s.phase != WaPhase.PLAY || !s.stillPlaying(name)) return
        // سوال کمتر = امتیاز بیشتر: هر سوالِ نپرسیده یک امتیاز است
        val gained = s.questionsLeftOf(name).coerceAtLeast(1)
        mutateSnapshot { snap ->
            snap.copy(
                guessedOrder = snap.guessedOrder + name,
                players = snap.players.map { p ->
                    if (sameName(p.name, name)) p.copy(totalScore = p.totalScore + gained) else p
                },
            )
        }
        maybeFinishRound()
    }

    private fun maybeFinishRound() {
        if (_uiState.value.role != WaNetRole.HOST) return
        val s = _uiState.value.snapshot
        if (s.phase != WaPhase.PLAY) return
        val waiting = s.connectedPlayers.filter { s.stillPlaying(it.name) }
        if (waiting.isEmpty()) {
            mutateSnapshot { it.copy(phase = WaPhase.ROUND_RESULT) }
        }
    }

    // ================= هسته‌ی همگام‌سازی =================

    private fun mutateSnapshot(transform: (WaSnapshot) -> WaSnapshot) {
        val next = transform(_uiState.value.snapshot)
        setSnapshot(next)
        server?.broadcast(WaMessage.State(next))
    }

    private fun setSnapshot(next: WaSnapshot) {
        val prev = _uiState.value.snapshot
        val myName = _uiState.value.myName
        _uiState.update { it.copy(snapshot = next) }
        // رویدادهای صوتی فقط روی گذارِ واقعی وضعیت — نه بازساخت صفحه بعد از چرخش
        if (prev.phase != next.phase) {
            when (next.phase) {
                WaPhase.COUNTDOWN -> startCountdown()
                WaPhase.PLAY -> _soundEvents.tryEmit(WaSoundEvent.ROUND_START)
                WaPhase.ROUND_RESULT -> _soundEvents.tryEmit(WaSoundEvent.ROUND_END)
                else -> Unit
            }
            if (prev.phase == WaPhase.COUNTDOWN && next.phase != WaPhase.COUNTDOWN) {
                countdownJob?.cancel()
                countdownJob = null
            }
        }
        if (myName.isNotBlank() && !prev.isOut(myName) && next.isOut(myName)) {
            _soundEvents.tryEmit(WaSoundEvent.OUT)
        }
        updateNodSensor()
    }

    /** حسگر فقط وقتی فعال است که وسط راند باشم: کلمه دارم، نه جواب داده‌ام نه سوخته‌ام */
    private fun updateNodSensor() {
        val st = _uiState.value
        val shouldListen = st.localScreen == WaLocalScreen.IN_GAME &&
            st.snapshot.phase == WaPhase.PLAY &&
            st.iAmStillPlaying
        if (shouldListen == sensorActive) return
        sensorActive = shouldListen
        if (shouldListen) {
            // تا وقتی گوشی صاف روی پیشانی ننشسته، تکان‌های جابه‌جایی سوال حساب نشود
            neutral = false
            sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sensor ->
                sensorManager.registerListener(sensorListener, sensor, SensorManager.SENSOR_DELAY_GAME)
            }
        } else {
            sensorManager?.unregisterListener(sensorListener)
        }
    }

    private inline fun hostOnly(block: () -> Unit) {
        if (_uiState.value.role == WaNetRole.HOST) block()
    }

    // ================= خروج =================

    fun leaveGame() {
        nsd.release()
        client?.close()
        client = null
        server?.stop()
        server = null
        keepAlive.release()
        countdownJob?.cancel()
        countdownJob = null
        sensorManager?.unregisterListener(sensorListener)
        sensorActive = false
        val name = _uiState.value.myName
        _uiState.value = WhoAmIUiState(myName = name)
    }

    fun backToEntryFromJoin() {
        nsd.stopDiscovery()
        _uiState.update { it.copy(localScreen = WaLocalScreen.ENTRY, connectError = null, connecting = false) }
    }

    override fun onCleared() {
        super.onCleared()
        leaveGame()
    }
}
