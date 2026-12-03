package com.navidabbasian.kibord.games.nofoozi.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.navidabbasian.kibord.core.analytics.Analytics
import com.navidabbasian.kibord.core.content.ContentBank
import com.navidabbasian.kibord.core.content.PlayedContentStore
import com.navidabbasian.kibord.core.net.NetSession
import com.navidabbasian.kibord.core.net.NetUiState
import com.navidabbasian.kibord.core.net.online.StoredOnlineRoom
import com.navidabbasian.kibord.games.esmfamil.model.sameName
import com.navidabbasian.kibord.games.nofoozi.engine.NfEngine
import com.navidabbasian.kibord.games.nofoozi.model.NF_MIN_PLAYERS
import com.navidabbasian.kibord.games.nofoozi.model.NfPair
import com.navidabbasian.kibord.games.nofoozi.model.NfPhase
import com.navidabbasian.kibord.games.nofoozi.model.NfPlayer
import com.navidabbasian.kibord.games.nofoozi.model.NfSnapshot
import com.navidabbasian.kibord.games.nofoozi.model.undercoverCountFor
import com.navidabbasian.kibord.games.nofoozi.net.NfMessage
import com.navidabbasian.kibord.games.nofoozi.net.decodeNfMessage
import com.navidabbasian.kibord.games.nofoozi.net.encode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/** صفحه‌های محلیِ قبل از ورود به جریان مشترک بازی */
enum class NfLocalScreen { ENTRY, JOIN, IN_GAME }

data class NofooziUiState(
    val localScreen: NfLocalScreen = NfLocalScreen.ENTRY,
    /** از [NetSession] کپی می‌شود تا صفحه‌های داخل بازی فقط همین حالت را بخوانند */
    val myName: String = "",
    val isHost: Boolean = false,
    /** تعدادِ راندی که میزبان پیش از ساختن اتاق انتخاب می‌کند */
    val pendingRounds: Int = 3,
    /** میزبان: عکس کامل؛ مهمان: عکسِ سانسورشده از دیدِ خودش */
    val snapshot: NfSnapshot = NfSnapshot(),
) {
    val me: NfPlayer? get() = snapshot.player(myName)
    val myWord: String get() = snapshot.wordOf(myName)
    val iHaveSeen: Boolean get() = snapshot.hasSeen(myName)
    val myVote: String? get() = snapshot.voteOf(myName)
    /** من نفوذیِ این راند بودم؟ فقط صفحه‌ی نتیجه از این استفاده می‌کند */
    val iWasUndercover: Boolean get() = snapshot.isUndercover(myName)
}

/**
 * موتور کلمه‌ی نفوذی — دو نقش در یک ویومدل:
 * میزبان: مرجع حقیقت؛ قوانین در [NfEngine] است و برای هر مهمان عکسِ سانسورشده‌ی
 * خودش فرستاده می‌شود (کلمه‌ی بقیه و هویت نفوذی تا نتیجه‌ی راند از شبکه رد نمی‌شود).
 * مهمان: فرمان می‌فرستد و هرچه از میزبان رسید همان را نشان می‌دهد.
 * شبکه (محلی و اینترنتی، اتاق پایدار، وصل‌شدن دوباره) کارِ [NetSession] مشترک است.
 */
class NofooziViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(NofooziUiState())
    val uiState: StateFlow<NofooziUiState> = _uiState.asStateFlow()

    private val session = NetSession(
        app = application,
        scope = viewModelScope,
        gameId = GAME_ID,
        encode = { m: NfMessage -> m.encode() },
        decode = ::decodeNfMessage,
        host = HostSide(),
        guest = GuestSide(),
    )

    /** وضعیت اتصال برای صفحه‌های مشترک شبکه */
    val net: StateFlow<NetUiState> = session.state

    private val isHost: Boolean get() = session.current.isHost

    private val json = Json { ignoreUnknownKeys = true }
    private val playedStore = PlayedContentStore(application)
    private var allPairs: List<NfPair> = emptyList()

    init {
        allPairs = try {
            json.decodeFromString<List<NfPair>>(ContentBank.open(application, "nofoozi.json"))
        } catch (_: Exception) {
            emptyList()
        }.filter { it.word.isNotBlank() && it.similar.isNotBlank() }
        // اسم و نقشِ شبکه‌ای به وضعیتِ صفحه‌های بازی هم می‌رسد
        viewModelScope.launch {
            session.state.collect { n ->
                _uiState.update { it.copy(myName = n.myName.trim(), isHost = n.isHost) }
            }
        }
    }

    // ================= ورود و پیوستن =================

    fun setMyName(name: String) = session.setMyName(name)

    fun setOnline(on: Boolean) {
        session.setOnline(on)
    }

    /** تعداد راند: پیش از ساخت اتاق، و در لابی هم قابل تغییر */
    fun setTotalRounds(rounds: Int) {
        val r = rounds.coerceIn(1, 10)
        _uiState.update { it.copy(pendingRounds = r) }
        if (isHost && _uiState.value.snapshot.phase == NfPhase.LOBBY) {
            mutateSnapshot { NfEngine.setRounds(it, r) }
        }
    }

    /** میزبان شو — روی وای‌فای یا اینترنت، بسته به سوییچ */
    fun hostGame() {
        if (session.current.online) session.hostOnline() else session.hostLan()
    }

    fun openJoinScreen() {
        if (session.current.myName.isBlank()) return
        _uiState.update { it.copy(localScreen = NfLocalScreen.JOIN) }
        session.startDiscovery()
    }

    fun joinLan(address: String, port: Int) = session.joinLan(address, port)

    fun joinOnline(code: String) = session.joinOnline(code)

    fun backToEntryFromJoin() {
        session.backFromJoin()
        _uiState.update { it.copy(localScreen = NfLocalScreen.ENTRY) }
    }

    /** میزبان از لابی منصرف شد */
    fun cancelHosting() {
        session.cancelHosting()
        _uiState.update { NofooziUiState(myName = session.current.myName, pendingRounds = it.pendingRounds) }
    }

    fun resumeOnline() = session.resumeOnline()

    fun discardResume() = session.discardResume()

    fun reconnectOnline() = session.reconnectOnline()

    // ================= شروع و فرمان‌های داخل بازی =================

    fun startGame() = hostOnly {
        val s = _uiState.value.snapshot
        val playerCount = s.players.count { it.connected }
        if (playerCount < NF_MIN_PLAYERS) return@hostOnly
        Analytics.gameSetup(
            "players" to playerCount,
            "rounds" to s.totalRounds,
            "undercovers" to undercoverCountFor(playerCount),
            "net" to session.analyticsNet,
        )
        val next = NfEngine.deal(s, drawPair() ?: return@hostOnly, roundIndex = 1, resetScores = true) ?: return@hostOnly
        mutateSnapshot { next }
    }

    private fun drawPair(): NfPair? {
        if (allPairs.isEmpty()) return null
        val played = playedStore.played(PLAYED_KEY)
        var fresh = allPairs.filter { it.word !in played }
        if (fresh.isEmpty()) {
            playedStore.clear(PLAYED_KEY)
            fresh = allPairs
        }
        val pair = fresh.random()
        playedStore.markPlayed(PLAYED_KEY, pair.word)
        return pair
    }

    /** «کلمه‌مو دیدم» */
    fun markSeen() {
        val st = _uiState.value
        if (st.snapshot.phase != NfPhase.REVEAL || st.iHaveSeen) return
        if (st.isHost) hostMarkSeen(st.myName) else session.send(NfMessage.Seen)
    }

    /** میزبان: بحث تمام، بریم رای‌گیری */
    fun startVoting() = hostOnly {
        val next = NfEngine.startVote(_uiState.value.snapshot) ?: return@hostOnly
        mutateSnapshot { next }
    }

    /** رای به متهم — تا وقتی همه رای نداده‌اند قابل عوض‌کردن است */
    fun vote(target: String) {
        val st = _uiState.value
        if (st.snapshot.phase != NfPhase.VOTE || sameName(target, st.myName)) return
        if (st.isHost) hostApplyVote(st.myName, target) else session.send(NfMessage.Vote(target))
    }

    /** میزبان: راند بعد یا اعلام برنده */
    fun proceedFromResult() = hostOnly {
        val next = NfEngine.nextRound(_uiState.value.snapshot, ::drawPair) ?: return@hostOnly
        mutateSnapshot { next }
    }

    /** میزبان: بازی دوباره با همان جمع */
    fun playAgain() = hostOnly {
        Analytics.gameReplay()
        mutateSnapshot { NfEngine.playAgain(it) }
    }

    fun winners(): List<NfPlayer> = NfEngine.winners(_uiState.value.snapshot)

    // ================= منطق میزبان =================

    private fun hostMarkSeen(playerName: String) {
        val next = NfEngine.markSeen(_uiState.value.snapshot, playerName) ?: return
        mutateSnapshot { next }
        maybeFinishReveal()
    }

    private fun maybeFinishReveal() {
        if (!isHost) return
        val s = _uiState.value.snapshot
        val next = NfEngine.advanceReveal(s)
        if (next !== s) mutateSnapshot { next }
    }

    private fun hostApplyVote(voter: String, target: String) {
        val next = NfEngine.vote(_uiState.value.snapshot, voter, target) ?: return
        mutateSnapshot { next }
        maybeFinishVote()
    }

    private fun maybeFinishVote() {
        if (!isHost) return
        val next = NfEngine.resolveVote(_uiState.value.snapshot) ?: return
        mutateSnapshot { next }
    }

    // ================= هسته‌ی همگام‌سازی =================

    /** تغییر وضعیت توسط میزبان + پخش برای همه (هر مهمان عکسِ سانسورشده‌ی خودش را می‌گیرد) */
    private fun mutateSnapshot(transform: (NfSnapshot) -> NfSnapshot) {
        setSnapshot(transform(_uiState.value.snapshot))
        pushState()
    }

    private fun setSnapshot(next: NfSnapshot) {
        _uiState.update { it.copy(snapshot = next) }
    }

    private fun pushState() {
        if (!isHost) return
        val host = session.current.myName.trim()
        val guests = _uiState.value.snapshot.players.map { it.name }.filterNot { sameName(it, host) }
        session.pushToAll(guests)
    }

    private inline fun hostOnly(block: () -> Unit) {
        if (isHost) block()
    }

    private fun lobbyOf(name: String, rounds: Int) = NfSnapshot(
        phase = NfPhase.LOBBY,
        players = listOf(NfPlayer(name = name, colorIndex = 0)),
        hostName = name,
        totalRounds = rounds,
    )

    /** آنچه میزبان باید جواب بدهد */
    private inner class HostSide : NetSession.HostCallbacks<NfMessage> {

        override fun acceptJoin(name: String): String? {
            if (_uiState.value.localScreen != NfLocalScreen.IN_GAME) return "بازی‌ای در کار نیست"
            val result = NfEngine.acceptJoin(_uiState.value.snapshot, name)
            if (result.error == null) mutateSnapshot { result.snapshot }
            return result.error
        }

        override fun onCommand(name: String, msg: NfMessage) {
            when (msg) {
                is NfMessage.Seen -> hostMarkSeen(name)
                is NfMessage.Vote -> hostApplyVote(name, msg.target)
                else -> Unit
            }
        }

        override fun onDisconnected(name: String) {
            if (!isHost) return
            mutateSnapshot { NfEngine.markDisconnected(it, name) }
            // با رفتن یک نفر، شرط «همه دیدند/همه رای دادند» شاید همین حالا برقرار شود
            maybeFinishReveal()
            maybeFinishVote()
        }

        override fun onRejoined(name: String) {
            mutateSnapshot { s ->
                s.copy(players = s.players.map { if (sameName(it.name, name)) it.copy(connected = true) else it })
            }
        }

        /** مهمان: عکس سانسورشده؛ نام خالی (ذخیره‌ی اتاق روی دیسک): عکس کامل */
        override fun stateFor(name: String): NfMessage {
            val s = _uiState.value.snapshot
            return NfMessage.State(if (name.isBlank()) s else NfEngine.viewFor(s, name))
        }

        override fun onRoomReady() {
            val name = session.current.myName.trim()
            val rounds = _uiState.value.pendingRounds
            _uiState.update { it.copy(localScreen = NfLocalScreen.IN_GAME, snapshot = lobbyOf(name, rounds)) }
        }

        override fun onResumeHost(stored: StoredOnlineRoom, decoded: NfMessage?) {
            val name = stored.name
            val saved = (decoded as? NfMessage.State)?.snapshot
                ?.takeIf { it.players.any { p -> sameName(p.name, name) } }
            // بقیه را «قطع» علامت می‌زنیم تا با join دوباره‌شان وصل شوند
            val snapshot = (saved ?: lobbyOf(name, _uiState.value.pendingRounds)).let { s ->
                s.copy(
                    hostName = name,
                    players = s.players.map { p -> p.copy(connected = sameName(p.name, name)) },
                )
            }
            _uiState.update { it.copy(localScreen = NfLocalScreen.IN_GAME, snapshot = snapshot) }
        }

        override fun onRoomFailed() {
            _uiState.update { it.copy(localScreen = NfLocalScreen.ENTRY) }
        }
    }

    /** مهمان: هرچه میزبان فرستاد، همان حقیقت است */
    private inner class GuestSide : NetSession.GuestCallbacks<NfMessage> {
        override fun onMessage(msg: NfMessage) {
            val snapshot = (msg as? NfMessage.State)?.snapshot ?: return
            _uiState.update { it.copy(localScreen = NfLocalScreen.IN_GAME, snapshot = snapshot) }
        }
    }

    // ================= خروج و پاک‌سازی =================

    /** خروجِ خواسته‌ی بازیکن: شبکه بسته و اتاق اینترنتیِ ذخیره‌شده هم پاک می‌شود */
    fun leaveGame() {
        session.leave()
        _uiState.update { NofooziUiState(pendingRounds = it.pendingRounds) }
    }

    /** بسته شدن صفحه یا کشته شدن اپ: شبکه جمع می‌شود ولی اتاقِ اینترنتی ذخیره می‌ماند */
    override fun onCleared() {
        super.onCleared()
        session.release()
    }

    companion object {
        const val PLAYED_KEY = "nofoozi"
        const val GAME_ID = "nofoozi"
    }
}
