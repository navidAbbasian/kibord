package com.navidabbasian.kibord.core.net

import android.app.Application
import com.navidabbasian.kibord.core.net.lan.LanClient
import com.navidabbasian.kibord.core.net.lan.LanDiscoveredGame
import com.navidabbasian.kibord.core.net.lan.LanNsd
import com.navidabbasian.kibord.core.net.lan.LanServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** نقش این گوشی در بازی چندگوشی */
enum class NetRole { NONE, HOST, CLIENT }

/**
 * وضعیتِ اتصالِ یک بازی چندگوشی — مستقل از خودِ بازی. وی‌مدلِ هر بازی این را
 * کنار وضعیت خودش نگه می‌دارد و صفحه‌های مشترکِ ورود/پیوستن/لابی همین را
 * نقاشی می‌کنند.
 */
data class NetUiState(
    val role: NetRole = NetRole.NONE,
    val myName: String = "",
    /** آدرس محلی میزبان برای اتصال دستی  */
    val hostAddress: String = "",
    val discovered: List<LanDiscoveredGame> = emptyList(),
    val connecting: Boolean = false,
    val connectError: String? = null,
    /** مهمان: ارتباط با میزبان قطع شد */
    val lostConnection: Boolean = false,
) {
    val isNetPlay: Boolean get() = role != NetRole.NONE
    val isHost: Boolean get() = role == NetRole.HOST
    val isClient: Boolean get() = role == NetRole.CLIENT
}

/**
 * جلسه‌ی چندگوشیِ یک بازی: میزبانی یا پیوستن، روی شبکه‌ی محلی یا اینترنت،
 * با کشف خودکار، اتاق پایدار و وصل‌شدنِ دوباره — همه‌ی چیزهایی که بین
 * بازی‌ها مشترک است. وی‌مدلِ بازی فقط منطقِ خودِ بازی را می‌نویسد.
 *
 * قرارداد: میزبان مرجع حقیقت است؛ مهمان فرمان می‌فرستد و وضعیت می‌گیرد.
 * [T] نوع پیام‌های بازی است (یک sealed class @Serializable).
 */
class NetSession<T>(
    private val app: Application,
    private val scope: CoroutineScope,
    /** شناسه‌ی بازی و پیشوند سرویس محلی */
    private val gameId: String,
    private val encode: (T) -> String,
    private val decode: (String) -> T?,
    private val host: HostCallbacks<T>,
    private val guest: GuestCallbacks<T>,
) {

    /** آنچه میزبان باید جواب بدهد */
    interface HostCallbacks<T> {
        /** بررسی ورود: پیام خطای فارسی یعنی رد، تهی یعنی خوش آمدی */
        fun acceptJoin(name: String): String?
        fun onCommand(name: String, msg: T)
        fun onDisconnected(name: String)
        fun onRejoined(name: String) {}

        /** عکس وضعیت از دیدِ همین مهمان (برای پنهان ماندنِ دست بقیه) */
        fun stateFor(name: String): T?

        /** اتاق بالا آمد  — وقتِ رفتن به لابی */
        fun onRoomReady()

    }

    interface GuestCallbacks<T> {
        /** هر چه میزبان فرستاد، همان حقیقت است */
        fun onMessage(msg: T)
    }

    private val _state = MutableStateFlow(NetUiState())
    val state: StateFlow<NetUiState> = _state.asStateFlow()

    private val nsd = LanNsd(app, namePrefix = "$gameId-")
    private val keepAlive = HostKeepAlive(app)
    private var server: TargetedHostLink<T>? = null
    private var client: ClientLink<T>? = null

    val current: NetUiState get() = _state.value

    private fun update(block: (NetUiState) -> NetUiState) {
        _state.value = block(_state.value)
    }

    // ================= هویت و راه =================

    fun setMyName(name: String) {
        update { it.copy(myName = name.take(16)) }
    }

    fun clearError() = update { it.copy(connectError = null, connecting = false) }

    // ================= میزبانی =================

    /** میزبانی روی شبکه‌ی محلی: سرور سوکتی + اعلام سرویس برای کشف خودکار */
    fun hostLan(): Boolean {
        val name = current.myName.trim()
        if (name.isBlank()) return false
        val srv = LanServer(
            scope = scope,
            encode = encode,
            decode = decode,
            onClientJoin = host::acceptJoin,
            onCommand = host::onCommand,
            onClientDisconnected = host::onDisconnected,
            latestStateFor = host::stateFor,
        )
        if (!srv.start()) {
            update { it.copy(connectError = "سرور روی این گوشی راه نیفتاد") }
            return false
        }
        server = srv
        keepAlive.acquire()
        nsd.register(name, srv.port)
        update {
            it.copy(
                role = NetRole.HOST,
                myName = name,
                hostAddress = LanNsd.localIpAddress() ?: "",
                connecting = false,
                connectError = null,
                lostConnection = false,
            )
        }
        host.onRoomReady()
        return true
    }

    /** میزبان: وضعیت تازه برای همه (هر مهمان عکسِ خودش را می‌گیرد) */
    fun pushToAll(names: Collection<String>) {
        val srv = server ?: return
        names.forEach { n -> host.stateFor(n)?.let { srv.sendTo(n, it) } }
    }

    /** میزبان: یک پیامِ یکسان برای همه (مثلاً چت) */
    fun broadcast(msg: T) {
        server?.broadcast(msg)
    }

    fun sendTo(name: String, msg: T) {
        server?.sendTo(name, msg)
    }

    /** مهمان: فرمان به میزبان */
    fun send(msg: T) {
        client?.send(msg)
    }

    /** میزبان از لابی منصرف شد — سرور جمع می‌شود */
    fun cancelHosting() {
        stopNetworking()
        update { it.copy(role = NetRole.NONE, hostAddress = "", connecting = false) }
    }

    // ================= پیوستن =================

    fun startDiscovery() {
        update { it.copy(discovered = emptyList(), connectError = null) }
        nsd.discover(
            onFound = { game ->
                update { st -> st.copy(discovered = st.discovered.filter { it.hostName != game.hostName } + game) }
            },
            onLost = { name ->
                update { st -> st.copy(discovered = st.discovered.filter { it.hostName != name }) }
            },
        )
    }

    fun stopDiscovery() = nsd.stopDiscovery()

    /** مهمان از صفحه‌ی پیوستن برگشت — اگر وصل شده بود، این خروجِ خواسته است */
    fun backFromJoin() {
        nsd.stopDiscovery()
        if (current.isClient) stopNetworking()
        update {
            it.copy(
                role = NetRole.NONE,
                connectError = null,
                connecting = false,
                lostConnection = false,
            )
        }
    }

    /** پیوستن محلی با آدرس (از کشف خودکار یا دستی) */
    fun joinLan(address: String, port: Int = LanServer.BASE_PORT) {
        val name = current.myName.trim()
        if (name.isBlank() || address.isBlank()) return
        update { it.copy(myName = name, connecting = true, connectError = null) }
        val c = LanClient(
            scope = scope,
            encode = encode,
            decode = decode,
            onMessage = guest::onMessage,
            onDisconnected = {
                if (current.isClient) {
                    update { it.copy(lostConnection = true) }
                }
            },
        )
        client = c
        c.connect(address, port, name) { error ->
            if (error != null) {
                client = null
                update { it.copy(connecting = false, connectError = error) }
            } else {
                nsd.stopDiscovery()
                update { it.copy(role = NetRole.CLIENT, connecting = false, connectError = null) }
            }
        }
    }

    // ================= خروج و پاک‌سازی =================

    /** خروجِ خواسته‌ی بازیکن: شبکه جمع می‌شود و وضعیت به حالت اول برمی‌گردد */
    fun leave() {
        stopNetworking()
        _state.value = NetUiState()
    }

    /** بسته شدن صفحه یا کشته شدن اپ: شبکه جمع می‌شود */
    fun release() = stopNetworking()

    private fun stopNetworking() {
        nsd.release()
        client?.close()
        client = null
        server?.stop()
        server = null
        keepAlive.release()
    }

}