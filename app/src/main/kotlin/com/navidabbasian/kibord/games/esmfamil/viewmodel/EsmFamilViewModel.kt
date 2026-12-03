package com.navidabbasian.kibord.games.esmfamil.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.navidabbasian.kibord.core.analytics.Analytics
import com.navidabbasian.kibord.core.net.NetRole
import com.navidabbasian.kibord.core.net.NetSession
import com.navidabbasian.kibord.core.net.NetUiState
import com.navidabbasian.kibord.core.net.online.StoredOnlineRoom
import com.navidabbasian.kibord.games.esmfamil.net.decodeEfMessage
import com.navidabbasian.kibord.games.esmfamil.net.encode
import com.navidabbasian.kibord.games.esmfamil.logic.EF_BOT_NAME
import com.navidabbasian.kibord.games.esmfamil.logic.EfBot
import com.navidabbasian.kibord.games.esmfamil.logic.EfBotLevel
import com.navidabbasian.kibord.games.esmfamil.logic.EfScoring
import com.navidabbasian.kibord.games.esmfamil.model.DEFAULT_TOPICS
import com.navidabbasian.kibord.games.esmfamil.model.EfAnswer
import com.navidabbasian.kibord.games.esmfamil.model.EfPhase
import com.navidabbasian.kibord.games.esmfamil.model.EfPlayer
import com.navidabbasian.kibord.games.esmfamil.model.EfSettings
import com.navidabbasian.kibord.games.esmfamil.model.COUNTDOWN_SECONDS
import com.navidabbasian.kibord.games.esmfamil.model.EfSnapshot
import com.navidabbasian.kibord.games.esmfamil.model.JUDGE_SCORES
import com.navidabbasian.kibord.games.esmfamil.model.MAX_PLAYERS
import com.navidabbasian.kibord.games.esmfamil.model.MIN_PLAYERS
import com.navidabbasian.kibord.games.esmfamil.model.REVIEW_SECONDS
import com.navidabbasian.kibord.core.util.nameKey
import com.navidabbasian.kibord.core.util.sameName
import com.navidabbasian.kibord.games.esmfamil.net.EfMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** نقش این گوشی در بازی */
enum class EfRole { NONE, HOST, CLIENT }

/** صفحه‌های محلیِ قبل از ورود به جریان مشترک بازی */
enum class EfLocalScreen { ENTRY, JOIN, IN_GAME }

data class EsmFamilUiState(
    val role: EfRole = EfRole.NONE,
    val localScreen: EfLocalScreen = EfLocalScreen.ENTRY,
    val myName: String = "",
    val snapshot: EfSnapshot = EfSnapshot(),
    val connecting: Boolean = false,
    val connectError: String? = null,
    /** فرم محلی جواب‌های من: موضوع → کلمه */
    val myAnswers: Map<String, String> = emptyMap(),
    /** آدرس این گوشی برای اتصال دستی مهمان‌ها */
    val hostAddress: String = "",
    /** ارتباط با میزبان قطع شد */
    val lostConnection: Boolean = false,
    /** بازی اینترنتی با کد اتاق، به‌جای وای‌فای محلی */
    val onlineMode: Boolean = false,
    /** کد اتاق اینترنتی — میزبان آن را ساخته، مهمان با آن وصل شده */
    val roomCode: String = "",
    /** بازی تک‌نفره با ربات — بدون هیچ شبکه‌ای */
    val botMode: Boolean = false,
    val botLevel: EfBotLevel = EfBotLevel.NORMAL,
    /** اتاق اینترنتیِ نیمه‌کاره‌ای که روی دیسک مانده و می‌شود ادامه‌اش داد */
    val resumable: StoredOnlineRoom? = null,
    /** (مهمان) میزبان لحظه‌ای غایب شده — منتظر برگشتش هستیم */
    val hostAway: Boolean = false,
    /** (مهمان) بعد از قطع ارتباط داریم دوباره به همان اتاق وصل می‌شویم */
    val reconnecting: Boolean = false,
) {
    val isHost: Boolean get() = role == EfRole.HOST
    val me: EfPlayer? get() = snapshot.player(myName)
    val myTurnToPick: Boolean get() = sameName(snapshot.pickerName, myName)
    /** من در فاز اعتراض «اعتراضی ندارم» زده‌ام */
    val iAmDoneReviewing: Boolean get() = snapshot.reviewDone.any { sameName(it, myName) }
    /** همه‌ی خانه‌ها با کلمه‌ی حداقل دوحرفی پر شده‌اند — شرط فعال‌شدن استپ */
    val allMyFieldsFilled: Boolean
        get() = snapshot.settings.topics.isNotEmpty() &&
            snapshot.settings.topics.all { (myAnswers[it]?.trim()?.length ?: 0) >= 2 }
}

/**
 * موتور اسم فامیل — دو نقش در یک ویومدل:
 * میزبان: مرجع حقیقت؛ منطق بازی را اجرا و عکس وضعیت را پخش می‌کند.
 * مهمان: فرمان می‌فرستد و هرچه از میزبان رسید همان را نشان می‌دهد.
 */
class EsmFamilViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(EsmFamilUiState())
    val uiState: StateFlow<EsmFamilUiState> = _uiState.asStateFlow()

    private val session = NetSession(
        app = application,
        scope = viewModelScope,
        gameId = GAME_ID,
        encode = { m: EfMessage -> m.encode() },
        decode = ::decodeEfMessage,
        host = HostSide(),
        guest = GuestSide(),
    )

    /** وضعیت اتصال برای صفحه‌های مشترک شبکه */
    val net: StateFlow<NetUiState> = session.state

    /** این گوشی مرجع حقیقت است؟ (میزبان شبکه یا بازی با ربات) */
    private val isHost: Boolean get() = session.current.isHost || _uiState.value.botMode
    private var tickerJob: Job? = null
    private var collectJob: Job? = null

    /** جواب‌های رسیده‌ی راند جاری (فقط میزبان) */
    private val collected = mutableMapOf<String, Map<String, String>>()
    private var roundApplied = false

    /** جواب‌های ربات برای راند جاری + کارهای زمان‌دار ربات */
    private var botAnswers: Map<String, String> = emptyMap()
    private var botActionJob: Job? = null
    private var botStopJob: Job? = null

    private val ctx: Application get() = getApplication()

    init {
        // وضعیت اتصال NetSession روی فیلدهای شبکه‌ایِ وضعیت بازی آینه می‌شود (صفحه‌ها همین‌ها را می‌خوانند)
        viewModelScope.launch {
            session.state.collect { n ->
                _uiState.update {
                    it.copy(
                        // حالت ربات شبکه ندارد ولی میزبانِ خودش است
                        role = if (it.botMode) EfRole.HOST else when (n.role) {
                            NetRole.HOST -> EfRole.HOST
                            NetRole.CLIENT -> EfRole.CLIENT
                            NetRole.NONE -> EfRole.NONE
                        },
                        myName = n.myName.trim(),
                        onlineMode = n.online,
                        roomCode = n.roomCode,
                        hostAddress = n.hostAddress,
                        connecting = n.connecting,
                        connectError = n.connectError,
                        lostConnection = n.lostConnection,
                        hostAway = n.hostAway,
                        reconnecting = n.reconnecting,
                        resumable = n.resumable,
                    )
                }
            }
        }
    }

    // ================= ورود و اتصال (کارِ NetSession مشترک) =================

    fun setMyName(name: String) = session.setMyName(name)

    fun setOnlineMode(on: Boolean) {
        session.setOnline(on)
    }

    /** میزبان شو — روی وای‌فای یا اینترنت، بسته به سوییچ */
    fun hostGame() {
        if (session.current.online) session.hostOnline() else session.hostLan()
    }

    /** پیوستن اینترنتی با کد اتاق */
    fun joinOnline(code: String) = session.joinOnline(code)

    /** (مهمان) بعد از «ارتباط قطع شد»: با همان اسم به همان اتاق برگرد */
    fun reconnectOnline() = session.reconnectOnline()

    /** ادامه‌ی بازی اینترنتی‌ای که روی دیسک مانده — با همان کد و همان اسم */
    fun resumeOnline() = session.resumeOnline()

    /** بی‌خیالِ اتاق نیمه‌کاره */
    fun discardResume() = session.discardResume()

    /** بعد از بازیابیِ وضعیت میزبان، کارهای زمان‌دارِ فاز جاری از نو راه می‌افتند */
    private fun resumeHostTimers(s: EfSnapshot) {
        collected.clear()
        roundApplied = s.answers.isNotEmpty()
        when (s.phase) {
            EfPhase.COUNTDOWN -> startCountdownTicker()
            EfPhase.PLAYING -> startTicker()
            EfPhase.REVIEW -> if (s.answers.isEmpty()) {
                // وسطِ جمع‌کردن جواب‌ها بودیم؛ مهلت بیشتری می‌دهیم تا مهمان‌ها برگردند
                collectJob?.cancel()
                collectJob = viewModelScope.launch {
                    delay(8_000)
                    hostComputeReview()
                }
            }
            else -> Unit
        }
    }


    private fun lobbyOf(name: String) = EfSnapshot(
        phase = EfPhase.LOBBY,
        players = listOf(EfPlayer(name = name, colorIndex = 0)),
        hostName = name,
        settings = EfSettings(),
    )

    /** آنچه میزبان باید جواب بدهد */
    private inner class HostSide : NetSession.HostCallbacks<EfMessage> {

        /** بررسی ورود مهمان جدید — تهی یعنی پذیرفته شد */
        override fun acceptJoin(name: String): String? {
            val snapshot = _uiState.value.snapshot
            val existing = snapshot.player(name)
            return when {
                name.isBlank() -> "اسم خالی است"
                existing != null && !existing.connected -> {
                    // برگشتِ بازیکن قطع‌شده با همان اسم
                    mutateSnapshot { s ->
                        s.copy(players = s.players.map { if (sameName(it.name, name)) it.copy(connected = true) else it })
                    }
                    null
                }

                existing != null -> "این اسم الان توی بازیه — یک اسم دیگر انتخاب کن"
                snapshot.phase != EfPhase.LOBBY -> "بازی شروع شده — منتظر دست بعدی باش"
                snapshot.players.size >= MAX_PLAYERS -> "ظرفیت بازی پر است"
                else -> {
                    mutateSnapshot { s ->
                        s.copy(players = s.players + EfPlayer(name = name, colorIndex = s.players.size))
                    }
                    null
                }
            }
        }

        override fun onCommand(name: String, msg: EfMessage) = handleCommand(name, msg)

        override fun onDisconnected(name: String) = handleDisconnect(name)

        override fun stateFor(name: String): EfMessage = EfMessage.State(_uiState.value.snapshot)

        override fun onRoomReady() {
            val name = session.current.myName.trim()
            _uiState.update { it.copy(localScreen = EfLocalScreen.IN_GAME) }
            setSnapshot(lobbyOf(name))
        }

        /** وضعیت ذخیره‌شده برمی‌گردد؛ بقیه تا دوباره join نزنند «قطع» حساب می‌شوند */
        override fun onResumeHost(stored: StoredOnlineRoom, decoded: EfMessage?) {
            val name = stored.name
            val saved = (decoded as? EfMessage.State)?.snapshot
            val restored = saved?.copy(
                hostName = name,
                players = saved.players.map { p -> p.copy(connected = sameName(p.name, name)) },
            )?.let { snap ->
                // نوبتِ انتخاب حرف نباید روی کسی بماند که هنوز برنگشته
                if (snap.phase == EfPhase.LETTER_PICK && snap.player(snap.pickerName)?.connected != true) {
                    snap.copy(pickerName = nextConnectedAfter(snap, snap.pickerName))
                } else snap
            }
            _uiState.update { it.copy(localScreen = EfLocalScreen.IN_GAME) }
            setSnapshot(restored ?: lobbyOf(name))
            if (restored != null) resumeHostTimers(restored)
        }

        override fun onRoomFailed() {
            _uiState.update { it.copy(localScreen = EfLocalScreen.ENTRY) }
        }
    }

    /** مهمان: هرچه میزبان فرستاد، همان حقیقت است */
    private inner class GuestSide : NetSession.GuestCallbacks<EfMessage> {
        override fun onMessage(msg: EfMessage) = handleServerMessage(msg)
    }

    private fun handleDisconnect(name: String) {
        if (!isHost) return
        mutateSnapshot { s ->
            s.copy(players = s.players.map { if (sameName(it.name, name)) it.copy(connected = false) else it })
        }
        val s = _uiState.value.snapshot
        // اگر نوبت انتخاب حرفِ همین بازیکن بود، نوبت به نفر بعدی متصل می‌رسد
        if (s.phase == EfPhase.LETTER_PICK && sameName(s.pickerName, name)) {
            mutateSnapshot { snap -> snap.copy(pickerName = nextConnectedAfter(snap, name)) }
        }
    }

    // ================= بازی با ربات =================

    /** شروع بازی تک‌نفره با ربات — همان منطق میزبان، بدون سرور و شبکه */
    fun startBotGame() {
        val name = _uiState.value.myName.trim()
        if (name.isBlank()) return
        val snapshot = EfSnapshot(
            phase = EfPhase.LOBBY,
            players = listOf(
                EfPlayer(name = name, colorIndex = 0),
                EfPlayer(name = EF_BOT_NAME, colorIndex = 1),
            ),
            hostName = name,
            settings = EfSettings(),
        )
        _uiState.update {
            it.copy(
                role = EfRole.HOST,
                localScreen = EfLocalScreen.IN_GAME,
                myName = name,
                botMode = true,
                connectError = null,
            )
        }
        setSnapshot(snapshot)
    }

    fun setBotLevel(level: EfBotLevel) = hostOnly {
        _uiState.update { it.copy(botLevel = level) }
    }

    /** عوارض جانبی نوبت ربات — بعد از هر گذار وضعیت در حالت ربات صدا زده می‌شود */
    private fun runBotSideEffects(prev: EfSnapshot, next: EfSnapshot) {
        val st = _uiState.value
        if (!st.botMode || st.role != EfRole.HOST) return

        // نوبت انتخاب حرف ربات: با مکثی انسانی یک حرف باقی‌مانده را برمی‌دارد
        val botTurnStarted = next.phase == EfPhase.LETTER_PICK &&
            sameName(next.pickerName, EF_BOT_NAME) &&
            (prev.phase != EfPhase.LETTER_PICK || !sameName(prev.pickerName, EF_BOT_NAME))
        if (botTurnStarted) {
            botActionJob?.cancel()
            botActionJob = viewModelScope.launch {
                delay(1800)
                val s = _uiState.value.snapshot
                if (s.phase == EfPhase.LETTER_PICK && sameName(s.pickerName, EF_BOT_NAME)) {
                    s.remainingLetters.randomOrNull()?.let { hostPickLetter(EF_BOT_NAME, it) }
                }
            }
        }

        // شروع راند: ربات جواب‌هایش را «می‌نویسد» و شاید برای استپ نقشه بکشد
        if (next.phase == EfPhase.PLAYING && prev.phase != EfPhase.PLAYING) {
            botAnswers = EfBot.answersFor(next.settings.topics, next.currentLetter, st.botLevel)
            botStopJob?.cancel()
            val fraction = st.botLevel.stopFraction
            if (next.settings.stopEnabled && fraction != null && EfBot.knowsAll(botAnswers)) {
                botStopJob = viewModelScope.launch {
                    delay((next.settings.roundSeconds * fraction * 1000).toLong())
                    if (_uiState.value.snapshot.phase == EfPhase.PLAYING) {
                        hostEndRound(stopper = EF_BOT_NAME)
                    }
                }
            }
        }

        // پایان راند: جواب‌های ربات مثل یک مهمان واقعی تحویل می‌شود
        if (next.phase == EfPhase.REVIEW && prev.phase == EfPhase.PLAYING) {
            botStopJob?.cancel()
            hostReceiveAnswers(EF_BOT_NAME, botAnswers)
        }

        // جدول اعتراض که آمد، ربات کمی نگاه می‌کند و «اعتراضی ندارم» می‌زند
        if (next.phase == EfPhase.REVIEW && next.answers.isNotEmpty() && prev.answers.isEmpty()) {
            botActionJob?.cancel()
            botActionJob = viewModelScope.launch {
                delay(1200)
                hostMarkReviewDone(EF_BOT_NAME)
            }
        }
    }

    // ================= تنظیمات میزبان =================

    fun toggleTopic(topic: String) = hostOnly {
        mutateSnapshot { s ->
            val topics = if (topic in s.settings.topics) s.settings.topics - topic
            else s.settings.topics + topic
            s.copy(settings = s.settings.copy(topics = topics))
        }
    }

    fun addCustomTopic(topic: String) = hostOnly {
        val clean = topic.trim()
        if (clean.isBlank()) return@hostOnly
        mutateSnapshot { s ->
            if (clean in s.settings.topics) s
            else s.copy(settings = s.settings.copy(topics = s.settings.topics + clean))
        }
    }

    fun setRoundSeconds(seconds: Int) = hostOnly {
        mutateSnapshot { s -> s.copy(settings = s.settings.copy(roundSeconds = seconds)) }
    }

    fun setTotalRounds(rounds: Int) = hostOnly {
        mutateSnapshot { s -> s.copy(settings = s.settings.copy(totalRounds = rounds.coerceIn(1, 15))) }
    }

    /** حالت استپ: روشن یعنی هر کس همه را پر کرد می‌تواند استپ بزند؛ خاموش یعنی همه تا آخرِ زمان می‌نویسند */
    fun setStopEnabled(enabled: Boolean) = hostOnly {
        mutateSnapshot { s -> s.copy(settings = s.settings.copy(stopEnabled = enabled)) }
    }

    fun startGame() = hostOnly {
        val s = _uiState.value.snapshot
        if (s.players.count { it.connected } < MIN_PLAYERS) return@hostOnly
        if (s.settings.topics.size < 2) return@hostOnly
        Analytics.gameSetup(
            "players" to s.players.count { it.connected },
            "rounds" to s.settings.totalRounds,
            "timer_s" to s.settings.roundSeconds,
            "topics" to s.settings.topics.size,
            "stop_enabled" to s.settings.stopEnabled,
            "bot" to _uiState.value.botMode,
        )
        mutateSnapshot { snap ->
            snap.copy(
                phase = EfPhase.LETTER_PICK,
                roundIndex = 1,
                pickerName = snap.hostName,
                usedLetters = emptyList(),
                currentLetter = "",
                answers = emptyList(),
                roundScores = emptyMap(),
            )
        }
    }

    // ================= پیوستن مهمان =================

    fun openJoinScreen() {
        if (session.current.myName.isBlank()) return
        _uiState.update { it.copy(localScreen = EfLocalScreen.JOIN) }
        session.startDiscovery()
    }

    fun joinLan(address: String, port: Int) = session.joinLan(address, port)

    private fun handleServerMessage(msg: EfMessage) {
        when (msg) {
            is EfMessage.State -> {
                _uiState.update { it.copy(localScreen = EfLocalScreen.IN_GAME) }
                setSnapshot(msg.snapshot)
            }
            else -> Unit
        }
    }

    // ================= فرمان‌های داخل بازی =================

    fun pickLetter(letter: String) {
        val st = _uiState.value
        if (!st.myTurnToPick || st.snapshot.phase != EfPhase.LETTER_PICK) return
        if (isHost) hostPickLetter(st.myName, letter) else session.send(EfMessage.PickLetter(letter))
    }

    fun updateAnswer(topic: String, text: String) {
        // کلمه‌ای که با حرفِ راند شروع نشود از همان اول قابل تایپ نیست
        val letter = _uiState.value.snapshot.currentLetter
        if (text.isNotBlank() && !EfScoring.startsWithLetter(text, letter)) return
        _uiState.update { it.copy(myAnswers = it.myAnswers + (topic to text)) }
    }

    fun pressStop() {
        val st = _uiState.value
        // در حالتِ بدون استپ اصلاً استپ پذیرفته نمی‌شود
        if (!st.snapshot.settings.stopEnabled) return
        if (st.snapshot.phase != EfPhase.PLAYING || !st.allMyFieldsFilled) return
        if (isHost) hostEndRound(stopper = st.myName) else session.send(EfMessage.StopRound)
    }

    fun voteReject(topic: String, owner: String, reject: Boolean) {
        val st = _uiState.value
        if (st.snapshot.phase != EfPhase.REVIEW || sameName(owner, st.myName)) return
        if (isHost) hostApplyVote(st.myName, topic, owner, reject)
        else session.send(EfMessage.Vote(topic, owner, reject))
    }

    /** «اعتراضی ندارم» — همه بزنند، فاز اعتراض زودتر بسته می‌شود */
    fun markReviewDone() {
        val st = _uiState.value
        if (st.snapshot.phase != EfPhase.REVIEW || st.iAmDoneReviewing) return
        if (st.isHost) hostMarkReviewDone(st.myName) else session.send(EfMessage.ReviewDone)
    }

    /** میزبان در فاز داوری: حکم امتیازی یک جواب (۰/۵/۱۰/۲۰) — دوباره زدن همان حکم، آن را برمی‌دارد */
    fun judgeSetScore(topic: String, owner: String, score: Int) = hostOnly {
        val s = _uiState.value.snapshot
        if (s.phase != EfPhase.JUDGE || score !in JUDGE_SCORES) return@hostOnly
        mutateSnapshot { snap ->
            val updated = snap.answers.map { a ->
                if (a.topic == topic && sameName(a.player, owner)) {
                    val newJudged = if (a.judgedScore == score) null else score
                    a.copy(judgedScore = newJudged, rejected = newJudged == 0)
                } else a
            }
            snap.copy(answers = EfScoring.computeScores(updated, snap.currentLetter))
        }
    }

    /** میزبان: پایان داوری و اعمال امتیازهای راند */
    fun proceedFromJudge() = hostOnly {
        val s = _uiState.value.snapshot
        if (s.phase != EfPhase.JUDGE || s.answers.isEmpty()) return@hostOnly
        applyRoundResult()
    }

    private fun applyRoundResult() {
        val s = _uiState.value.snapshot
        val roundScores = EfScoring.roundTotals(s.answers)
        mutateSnapshot { snap ->
            snap.copy(
                phase = EfPhase.ROUND_RESULT,
                roundScores = roundScores,
                players = snap.players.map { p ->
                    p.copy(totalScore = p.totalScore + (roundScores[p.name] ?: 0))
                },
            )
        }
    }

    /** میزبان: راند بعد یا اعلام برنده */
    fun proceedFromResult() = hostOnly {
        val s = _uiState.value.snapshot
        if (s.phase != EfPhase.ROUND_RESULT) return@hostOnly
        if (s.roundIndex >= s.settings.totalRounds || s.remainingLetters.isEmpty()) {
            mutateSnapshot { it.copy(phase = EfPhase.GAME_OVER) }
        } else {
            mutateSnapshot { snap ->
                snap.copy(
                    phase = EfPhase.LETTER_PICK,
                    roundIndex = snap.roundIndex + 1,
                    pickerName = nextConnectedAfter(snap, snap.pickerName),
                    currentLetter = "",
                    stopperName = "",
                    answers = emptyList(),
                    roundScores = emptyMap(),
                )
            }
        }
    }

    /** میزبان: بازی دوباره با همان جمع */
    fun playAgain() = hostOnly {
        Analytics.gameReplay()
        mutateSnapshot { s ->
            s.copy(
                phase = EfPhase.LOBBY,
                roundIndex = 0,
                usedLetters = emptyList(),
                currentLetter = "",
                stopperName = "",
                answers = emptyList(),
                roundScores = emptyMap(),
                players = s.players.map { it.copy(totalScore = 0) },
            )
        }
    }

    // ================= منطق میزبان =================

    private fun handleCommand(playerName: String, msg: EfMessage) {
        when (msg) {
            is EfMessage.PickLetter -> hostPickLetter(playerName, msg.letter)
            is EfMessage.StopRound -> hostEndRound(stopper = playerName)
            is EfMessage.Submit -> hostReceiveAnswers(playerName, msg.answers)
            is EfMessage.Vote -> hostApplyVote(playerName, msg.topic, msg.owner, msg.reject)
            is EfMessage.ReviewDone -> hostMarkReviewDone(playerName)
            else -> Unit
        }
    }

    private fun hostPickLetter(playerName: String, letter: String) {
        val s = _uiState.value.snapshot
        if (s.phase != EfPhase.LETTER_PICK || !sameName(s.pickerName, playerName)) return
        if (letter in s.usedLetters || letter.isBlank()) return
        collected.clear()
        roundApplied = false
        mutateSnapshot { snap ->
            snap.copy(
                phase = EfPhase.COUNTDOWN,
                currentLetter = letter,
                usedLetters = snap.usedLetters + letter,
                secondsLeft = COUNTDOWN_SECONDS,
                stopperName = "",
                answers = emptyList(),
                roundScores = emptyMap(),
            )
        }
        startCountdownTicker()
    }

    /** شمارش معکوس اعلام حرف — صفر یعنی لحظه‌ی «شروع!»؛ یک ثانیه بعدش راند واقعی آغاز می‌شود */
    private fun startCountdownTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000)
                val s = _uiState.value.snapshot
                if (s.phase != EfPhase.COUNTDOWN) break
                val left = s.secondsLeft - 1
                if (left < 0) {
                    mutateSnapshot {
                        it.copy(phase = EfPhase.PLAYING, secondsLeft = it.settings.roundSeconds)
                    }
                    startTicker()
                    break
                }
                mutateSnapshot { it.copy(secondsLeft = left) }
            }
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000)
                val s = _uiState.value.snapshot
                if (s.phase != EfPhase.PLAYING) break
                val left = s.secondsLeft - 1
                if (left <= 0) {
                    hostEndRound(stopper = "")
                    break
                }
                mutateSnapshot { it.copy(secondsLeft = left) }
            }
        }
    }

    private fun hostEndRound(stopper: String) {
        val s = _uiState.value.snapshot
        if (s.phase != EfPhase.PLAYING) return
        // استپِ بازیکن در حالتِ بدون استپ نادیده گرفته می‌شود؛ فقط پایانِ زمان راند را می‌بندد
        if (stopper.isNotBlank() && !s.settings.stopEnabled) return
        if (stopper.isNotBlank()) {
            // استپ فقط از بازیکنی پذیرفته می‌شود که واقعاً همه را پر کرده — میزبان جواب‌هایش را بعداً می‌گیرد
            tickerJob?.cancel()
        } else {
            tickerJob?.cancel()
        }
        mutateSnapshot { it.copy(phase = EfPhase.REVIEW, secondsLeft = 0, stopperName = stopper) }
        // مهلت کوتاه برای رسیدن جواب‌های همه؛ بعدش با هرچه رسیده حساب می‌کنیم
        collectJob?.cancel()
        collectJob = viewModelScope.launch {
            delay(2500)
            hostComputeReview()
        }
    }

    private fun hostReceiveAnswers(playerName: String, answers: Map<String, String>) {
        val s = _uiState.value.snapshot
        if (s.phase != EfPhase.REVIEW || roundApplied) return
        collected[nameKey(playerName)] = answers
        val connectedCount = s.players.count { it.connected }
        if (collected.size >= connectedCount) {
            collectJob?.cancel()
            hostComputeReview()
        }
    }

    private fun hostComputeReview() {
        if (roundApplied) return
        val s = _uiState.value.snapshot
        if (s.phase != EfPhase.REVIEW) return
        roundApplied = true
        val answers = s.players.filter { it.connected || collected.containsKey(nameKey(it.name)) }.flatMap { p ->
            s.settings.topics.map { topic ->
                EfAnswer(
                    player = p.name,
                    topic = topic,
                    text = collected[nameKey(p.name)]?.get(topic)?.trim().orEmpty(),
                )
            }
        }
        // فاز اعتراض تایمر ندارد — تا وقتی همه «نظرم را دادم» نزنند، بسته نمی‌شود
        mutateSnapshot {
            it.copy(
                answers = EfScoring.computeScores(answers, it.currentLetter),
                secondsLeft = 0,
                reviewDone = emptyList(),
            )
        }
    }

    private fun hostMarkReviewDone(playerName: String) {
        val s = _uiState.value.snapshot
        if (s.phase != EfPhase.REVIEW || s.answers.isEmpty()) return
        mutateSnapshot { snap ->
            snap.copy(reviewDone = snap.reviewDone.filterNot { sameName(it, playerName) } + playerName)
        }
        val snap = _uiState.value.snapshot
        val connectedNames = snap.players.filter { it.connected }.map { it.name }
        if (connectedNames.all { c -> snap.reviewDone.any { sameName(it, c) } }) {
            tickerJob?.cancel()
            finishReviewPhase()
        }
    }

    /** پایان فاز اعتراض: اگر اعتراضی نیست یکراست نتیجه، وگرنه داوری میزبان */
    private fun finishReviewPhase() {
        val s = _uiState.value.snapshot
        if (s.phase != EfPhase.REVIEW) return
        if (s.answers.none { it.rejectVotes.isNotEmpty() }) {
            applyRoundResult()
        } else {
            mutateSnapshot { it.copy(phase = EfPhase.JUDGE, secondsLeft = 0) }
        }
    }

    private fun hostApplyVote(voter: String, topic: String, owner: String, reject: Boolean) {
        val s = _uiState.value.snapshot
        if (s.phase != EfPhase.REVIEW || sameName(voter, owner)) return
        // در فاز اعتراض فقط اعتراض ثبت می‌شود؛ حکم نهایی با میزبان در فاز داوری است
        mutateSnapshot { snap ->
            snap.copy(
                answers = snap.answers.map { a ->
                    if (a.topic != topic || !sameName(a.player, owner)) a
                    else a.copy(
                        rejectVotes = if (reject) a.rejectVotes.filterNot { sameName(it, voter) } + voter
                        else a.rejectVotes.filterNot { sameName(it, voter) }
                    )
                }
            )
        }
    }

    private fun nextConnectedAfter(s: EfSnapshot, name: String): String {
        if (s.players.isEmpty()) return ""
        val start = s.players.indexOfFirst { sameName(it.name, name) }
        for (i in 1..s.players.size) {
            val candidate = s.players[(start + i) % s.players.size]
            if (candidate.connected) return candidate.name
        }
        return s.players.first().name
    }

    // ================= هسته‌ی همگام‌سازی =================

    /** میزبانِ شبکه: وضعیت تازه برای همه‌ی مهمان‌ها (و روی دیسک برای اتاق اینترنتی) */
    private fun pushState() {
        if (!session.current.isHost) return
        val host = session.current.myName.trim()
        session.pushToAll(_uiState.value.snapshot.players.map { it.name }.filterNot { sameName(it, host) })
    }

    /** تغییر وضعیت توسط میزبان + پخش برای همه */
    private fun mutateSnapshot(transform: (EfSnapshot) -> EfSnapshot) {
        val next = transform(_uiState.value.snapshot)
        setSnapshot(next)
        pushState()
    }

    /**
     * اعمال عکس جدید وضعیت (میزبان و مهمان از همین در می‌آیند) +
     * عوارض جانبی گذار فازها: خالی‌کردن فرم سر راند نو و ارسال خودکار جواب‌ها.
     */
    private fun setSnapshot(next: EfSnapshot) {
        val prev = _uiState.value.snapshot
        _uiState.update { it.copy(snapshot = next) }

        // شروع راند تازه: فرم من از نو
        if (next.phase == EfPhase.PLAYING && prev.phase != EfPhase.PLAYING) {
            _uiState.update { st ->
                st.copy(myAnswers = next.settings.topics.associateWith { "" })
            }
        }

        // پایان راند: جواب‌های من خودکار ارسال می‌شود
        if (next.phase == EfPhase.REVIEW && prev.phase == EfPhase.PLAYING) {
            val st = _uiState.value
            if (isHost) hostReceiveAnswers(st.myName, st.myAnswers)
            else session.send(EfMessage.Submit(st.myAnswers))
        }

        runBotSideEffects(prev, next)
    }

    private inline fun hostOnly(block: () -> Unit) {
        if (isHost) block()
    }

    // ================= خروج و پاک‌سازی =================

    /** خروجِ خواسته‌ی بازیکن: شبکه بسته و اتاق اینترنتیِ ذخیره‌شده هم فراموش می‌شود */
    fun leaveGame() {
        session.leave()
        stopEverything()
    }

    /** تایمرها و کارهای ربات متوقف می‌شوند */
    private fun cancelTimers() {
        tickerJob?.cancel()
        collectJob?.cancel()
        botActionJob?.cancel()
        botStopJob?.cancel()
        botAnswers = emptyMap()
        collected.clear()
    }

    /** تایمرها بسته و وضعیت از نو؛ شبکه را [session] جداگانه می‌بندد */
    private fun stopEverything() {
        cancelTimers()
        val name = _uiState.value.myName
        _uiState.value = EsmFamilUiState(myName = name)
    }

    fun backToEntryFromJoin() {
        session.backFromJoin()
        _uiState.update { it.copy(localScreen = EfLocalScreen.ENTRY, connectError = null, connecting = false) }
    }

    override fun onCleared() {
        super.onCleared()
        // فقط شبکه بسته می‌شود؛ اتاق اینترنتی روی دیسک می‌ماند تا بعداً ادامه‌اش بدهد
        session.release()
        cancelTimers()
    }

    private companion object {
        const val GAME_ID = "esm_famil"
    }
}
