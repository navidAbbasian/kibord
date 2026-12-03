package com.navidabbasian.kibord.games.mafia.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.navidabbasian.kibord.core.analytics.Analytics
import com.navidabbasian.kibord.core.net.NetSession
import com.navidabbasian.kibord.core.net.NetUiState
import com.navidabbasian.kibord.core.net.online.StoredOnlineRoom
import com.navidabbasian.kibord.games.esmfamil.model.sameName
import com.navidabbasian.kibord.games.mafia.engine.MfEngine
import com.navidabbasian.kibord.games.mafia.model.MfPhase
import com.navidabbasian.kibord.games.mafia.model.MfPlayer
import com.navidabbasian.kibord.games.mafia.model.MfRole
import com.navidabbasian.kibord.games.mafia.model.MfSnapshot
import com.navidabbasian.kibord.games.mafia.model.MfWinner
import com.navidabbasian.kibord.games.mafia.model.mafiaCountFor
import com.navidabbasian.kibord.games.mafia.net.MfMessage
import com.navidabbasian.kibord.games.mafia.net.decodeMfMessage
import com.navidabbasian.kibord.games.mafia.net.encode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** صفحه‌های محلیِ قبل از ورود به جریان مشترک بازی */
enum class MfLocalScreen { ENTRY, JOIN, IN_GAME }

data class MafiaUiState(
    val localScreen: MfLocalScreen = MfLocalScreen.ENTRY,
    /** از [NetSession] کپی می‌شود تا صفحه‌های داخل بازی فقط همین حالت را بخوانند */
    val myName: String = "",
    val isHost: Boolean = false,
    /** میزبان: عکس کامل؛ مهمان: عکسِ سانسورشده از دیدِ خودش */
    val snapshot: MfSnapshot = MfSnapshot(),
) {
    val me: MfPlayer? get() = snapshot.player(myName)
    val myRole: MfRole? get() = snapshot.roleOf(myName)
    val iAmAlive: Boolean get() = me?.alive == true
    val iHaveSeen: Boolean get() = snapshot.hasSeen(myName)
    val myDayVote: String? get() = snapshot.dayVoteOf(myName)
    val myMafiaVote: String? get() = snapshot.mafiaVoteOf(myName)

    /** من امشب اقدامم را انجام داده‌ام؟ */
    val iActedTonight: Boolean
        get() = when (myRole) {
            MfRole.MAFIA -> myMafiaVote != null
            MfRole.DOCTOR -> snapshot.doctorSave.isNotBlank()
            MfRole.DETECTIVE -> snapshot.detectiveCheck.isNotBlank()
            else -> true
        }
}

/**
 * موتور شب مافیا — دو نقش در یک ویومدل:
 * میزبان: مرجع حقیقت؛ نقش‌ها را قرعه می‌زند، شب را جمع‌بندی و رای روز را می‌شمارد
 * (همه‌ی قوانین در [MfEngine] است) و برای هر مهمان عکسِ سانسورشده‌ی خودش را می‌فرستد.
 * مهمان: فرمان می‌فرستد و هرچه از میزبان رسید همان را نشان می‌دهد.
 * شبکه (محلی و اینترنتی، اتاق پایدار و وصل‌شدن دوباره) کارِ [NetSession] مشترک است.
 */
class MafiaViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(MafiaUiState())
    val uiState: StateFlow<MafiaUiState> = _uiState.asStateFlow()

    private val session = NetSession(
        app = application,
        scope = viewModelScope,
        gameId = GAME_ID,
        encode = { m: MfMessage -> m.encode() },
        decode = ::decodeMfMessage,
        host = HostSide(),
        guest = GuestSide(),
    )

    /** وضعیت اتصال برای صفحه‌های مشترک شبکه */
    val net: StateFlow<NetUiState> = session.state

    private val isHost: Boolean get() = session.current.isHost
    private val isClient: Boolean get() = session.current.isClient

    init {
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

    /** میزبان شو — روی وای‌فای یا اینترنت، بسته به سوییچ */
    fun hostGame() {
        if (session.current.online) session.hostOnline() else session.hostLan()
    }

    fun openJoinScreen() {
        if (session.current.myName.isBlank()) return
        _uiState.update { it.copy(localScreen = MfLocalScreen.JOIN) }
        session.startDiscovery()
    }

    fun joinLan(address: String, port: Int) = session.joinLan(address, port)

    fun joinOnline(code: String) = session.joinOnline(code)

    fun backToEntryFromJoin() {
        session.backFromJoin()
        _uiState.update { it.copy(localScreen = MfLocalScreen.ENTRY) }
    }

    /** میزبان از لابی منصرف شد */
    fun cancelHosting() {
        session.cancelHosting()
        _uiState.value = MafiaUiState(myName = session.current.myName)
    }

    fun resumeOnline() = session.resumeOnline()

    fun discardResume() = session.discardResume()

    fun reconnectOnline() = session.reconnectOnline()

    // ================= شروع و فرمان‌های داخل بازی =================

    fun startGame() = hostOnly {
        val s = _uiState.value.snapshot
        val started = MfEngine.start(s) ?: return@hostOnly
        val connected = s.players.count { it.connected }
        Analytics.gameSetup(
            "players" to connected,
            "mafia_count" to mafiaCountFor(connected),
            "net" to session.analyticsNet,
        )
        mutateSnapshot { started }
    }

    /** «نقشم رو دیدم» */
    fun markSeen() {
        val st = _uiState.value
        if (st.snapshot.phase != MfPhase.ROLE_REVEAL || st.iHaveSeen) return
        if (st.isHost) hostMarkSeen(st.myName) else session.send(MfMessage.Seen)
    }

    /** اقدام شبانه‌ی من — معنایش را نقش من تعیین می‌کند */
    fun nightAction(target: String) {
        val st = _uiState.value
        if (st.snapshot.phase != MfPhase.NIGHT || !st.iAmAlive) return
        if (st.isHost) hostNightAction(st.myName, target) else session.send(MfMessage.NightAction(target))
    }

    /** میزبان: بحث روز تمام، بریم رای‌گیری */
    fun startDayVote() = hostOnly {
        val s = _uiState.value.snapshot
        if (s.phase != MfPhase.DAY_ANNOUNCE) return@hostOnly
        mutateSnapshot { it.copy(phase = MfPhase.DAY_VOTE, dayVotes = emptyMap()) }
    }

    /** رای روز — تا بسته‌شدن رای‌گیری قابل عوض‌کردن است */
    fun dayVote(target: String) {
        val st = _uiState.value
        if (st.snapshot.phase != MfPhase.DAY_VOTE || !st.iAmAlive || sameName(target, st.myName)) return
        if (st.isHost) hostApplyDayVote(st.myName, target) else session.send(MfMessage.DayVote(target))
    }

    /** میزبان: از نتیجه‌ی روز به شب بعد (یا پایان اگر برنده مشخص شد) */
    fun proceedFromDayResult() = hostOnly {
        val s = _uiState.value.snapshot
        if (s.phase != MfPhase.DAY_RESULT) return@hostOnly
        val winner = MfEngine.computeWinner(s)
        if (winner != MfWinner.NONE) {
            mutateSnapshot { it.copy(phase = MfPhase.GAME_OVER, winner = winner) }
        } else {
            mutateSnapshot {
                it.copy(
                    phase = MfPhase.NIGHT,
                    nightIndex = it.nightIndex + 1,
                    mafiaVotes = emptyMap(),
                    doctorSave = "",
                    detectiveCheck = "",
                    lastKilled = "",
                    lastSaved = false,
                    dayVotes = emptyMap(),
                    lastLynched = "",
                )
            }
        }
    }

    /** میزبان: بازی دوباره با همان جمع */
    fun playAgain() = hostOnly {
        Analytics.gameReplay()
        mutateSnapshot { s ->
            s.copy(
                phase = MfPhase.LOBBY,
                players = s.players.map { it.copy(alive = true) },
                roles = emptyMap(),
                nightIndex = 0,
                seen = emptyList(),
                mafiaVotes = emptyMap(),
                doctorSave = "",
                detectiveCheck = "",
                lastKilled = "",
                lastSaved = false,
                dayVotes = emptyMap(),
                lastLynched = "",
                winner = MfWinner.NONE,
            )
        }
    }

    // ================= منطق میزبان =================

    private fun hostMarkSeen(playerName: String) {
        val next = MfEngine.markSeen(_uiState.value.snapshot, playerName) ?: return
        mutateSnapshot { next }
        maybeFinishReveal()
    }

    private fun maybeFinishReveal() {
        if (!isHost) return
        val s = _uiState.value.snapshot
        val next = MfEngine.advanceReveal(s)
        if (next !== s) mutateSnapshot { next }
    }

    private fun hostNightAction(playerName: String, target: String) {
        val next = MfEngine.nightAction(_uiState.value.snapshot, playerName, target) ?: return
        mutateSnapshot { next }
        maybeResolveNight()
    }

    /** وقتی همه‌ی نقش‌های فعالِ زنده اقدام کردند، شب جمع‌بندی می‌شود */
    private fun maybeResolveNight() {
        if (!isHost) return
        val next = MfEngine.resolveNight(_uiState.value.snapshot) ?: return
        mutateSnapshot { next }
    }

    private fun hostApplyDayVote(voter: String, target: String) {
        val next = MfEngine.dayVote(_uiState.value.snapshot, voter, target) ?: return
        mutateSnapshot { next }
        maybeFinishDayVote()
    }

    private fun maybeFinishDayVote() {
        if (!isHost) return
        val next = MfEngine.resolveDayVote(_uiState.value.snapshot) ?: return
        mutateSnapshot { next }
    }

    // ================= هسته‌ی همگام‌سازی =================

    /** تغییر وضعیت توسط میزبان + پخش برای همه (هر مهمان عکسِ سانسورشده‌ی خودش را می‌گیرد) */
    private fun mutateSnapshot(transform: (MfSnapshot) -> MfSnapshot) {
        setSnapshot(transform(_uiState.value.snapshot))
        pushState()
    }

    private fun setSnapshot(next: MfSnapshot) {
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

    private fun lobbyOf(name: String) = MfSnapshot(
        phase = MfPhase.LOBBY,
        players = listOf(MfPlayer(name = name, colorIndex = 0)),
        hostName = name,
    )

    /** آنچه میزبان باید جواب بدهد */
    private inner class HostSide : NetSession.HostCallbacks<MfMessage> {

        override fun acceptJoin(name: String): String? {
            if (_uiState.value.localScreen != MfLocalScreen.IN_GAME) return "بازی‌ای در کار نیست"
            val result = MfEngine.acceptJoin(_uiState.value.snapshot, name)
            if (result.error == null) mutateSnapshot { result.snapshot }
            return result.error
        }

        override fun onCommand(name: String, msg: MfMessage) {
            when (msg) {
                is MfMessage.Seen -> hostMarkSeen(name)
                is MfMessage.NightAction -> hostNightAction(name, msg.target)
                is MfMessage.DayVote -> hostApplyDayVote(name, msg.target)
                else -> Unit
            }
        }

        override fun onDisconnected(name: String) {
            if (!isHost) return
            mutateSnapshot { MfEngine.markDisconnected(it, name) }
            // با رفتن یک نفر، شرط «همه دیدند/همه اقدام کردند» شاید همین حالا برقرار شود
            maybeFinishReveal()
            maybeResolveNight()
            maybeFinishDayVote()
        }

        override fun onRejoined(name: String) {
            mutateSnapshot { s ->
                s.copy(players = s.players.map { if (sameName(it.name, name)) it.copy(connected = true) else it })
            }
        }

        /** مهمان: عکس سانسورشده؛ نام خالی (ذخیره‌ی اتاق روی دیسک): عکس کامل */
        override fun stateFor(name: String): MfMessage {
            val s = _uiState.value.snapshot
            return MfMessage.State(if (name.isBlank()) s else MfEngine.viewFor(s, name))
        }

        override fun onRoomReady() {
            val name = session.current.myName.trim()
            _uiState.update { it.copy(localScreen = MfLocalScreen.IN_GAME, snapshot = lobbyOf(name)) }
        }

        override fun onResumeHost(stored: StoredOnlineRoom, decoded: MfMessage?) {
            val name = stored.name
            val saved = (decoded as? MfMessage.State)?.snapshot
                ?.takeIf { it.players.any { p -> sameName(p.name, name) } }
            // بقیه را «قطع» علامت می‌زنیم تا با join دوباره‌شان وصل شوند
            val snapshot = (saved ?: lobbyOf(name)).let { s ->
                s.copy(
                    hostName = name,
                    players = s.players.map { p -> p.copy(connected = sameName(p.name, name)) },
                )
            }
            _uiState.update { it.copy(localScreen = MfLocalScreen.IN_GAME, snapshot = snapshot) }
        }

        override fun onRoomFailed() {
            _uiState.update { it.copy(localScreen = MfLocalScreen.ENTRY) }
        }
    }

    /** مهمان: هرچه میزبان فرستاد، همان حقیقت است */
    private inner class GuestSide : NetSession.GuestCallbacks<MfMessage> {
        override fun onMessage(msg: MfMessage) {
            val snapshot = (msg as? MfMessage.State)?.snapshot ?: return
            _uiState.update { it.copy(localScreen = MfLocalScreen.IN_GAME, snapshot = snapshot) }
        }
    }

    // ================= خروج و پاک‌سازی =================

    /** خروجِ خواسته‌ی بازیکن: شبکه بسته و اتاق اینترنتیِ ذخیره‌شده هم پاک می‌شود */
    fun leaveGame() {
        session.leave()
        _uiState.value = MafiaUiState()
    }

    /** بسته شدن صفحه یا کشته شدن اپ: شبکه جمع می‌شود ولی اتاقِ اینترنتی ذخیره می‌ماند */
    override fun onCleared() {
        super.onCleared()
        session.release()
    }

    private companion object {
        const val GAME_ID = "mafia"
    }
}
