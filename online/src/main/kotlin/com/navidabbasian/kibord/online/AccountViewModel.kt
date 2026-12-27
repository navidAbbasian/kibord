package com.navidabbasian.kibord.online

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.navidabbasian.kibord.protocol.AuthResponse
import com.navidabbasian.kibord.protocol.LoginRequest
import com.navidabbasian.kibord.protocol.RegisterRequest
import com.navidabbasian.kibord.protocol.UserDto
import com.navidabbasian.kibord.protocol.Validation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.SocketTimeoutException
import javax.net.ssl.SSLException

enum class AccountAction { RESTORE, CHECK_NAME, LOGIN, REGISTER, GUEST, LOGOUT, AVATAR }

data class AccountState(
    val user: UserDto? = null,
    val busy: AccountAction? = null,
    val error: String? = null,
    val availableName: String? = null,
    val retryRestore: Boolean = false,
    val temporary: Boolean = false,
)

/** فقط در اولین بازدید از تب آنلاین ساخته می‌شود. هیچ دادهٔ ورود در وضعیت قابل ذخیرهٔ رابط نیست. */
class AccountViewModel internal constructor(
    private val backend: OnlineBackend,
    private val store: SessionStore,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    constructor(app: Application) : this(AccountApi(), DeviceSession(app))

    private val current = MutableStateFlow(AccountState())
    val state = current.asStateFlow()
    private var token: String? = null

    init { restore() }

    fun createArena(userId: String) = ArenaViewModel {
        token?.takeIf { current.value.user?.id == userId }?.let { ArenaSocket(it) }
    }

    fun createDooz(userId: String) = DoozViewModel {
        token?.takeIf { current.value.user?.id == userId }?.let { DoozSocket(it) }
    }

    fun clearError() {
        if (!current.value.retryRestore) current.value = current.value.copy(error = null, availableName = null)
    }

    fun restore() = runAction(AccountAction.RESTORE) {
        val saved = token ?: withContext(io) {
            try {
                store.read()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                store.clear()
                null
            }
        }
        if (saved == null) {
            current.value = AccountState()
            return@runAction
        }
        token = saved
        val profile = try {
            backend.me(saved)
        } catch (e: ApiFailure) {
            if (e.status != 401) throw e
            discard("مهلت ورود تموم شده. دوباره وارد شو.")
            return@runAction
        }
        current.value = AccountState(user = profile, temporary = current.value.temporary)
    }

    fun checkUsername(username: String) {
        if (current.value.busy != null) return
        val normalized = Validation.normalizeUsername(username)
        val issue = Validation.username(normalized)
        if (issue != null) {
            current.value = current.value.copy(error = issue, availableName = null)
            return
        }
        runAction(AccountAction.CHECK_NAME) {
            if (!backend.usernameAvailable(normalized)) throw ApiFailure(409, "taken")
            current.value = current.value.copy(availableName = normalized, busy = null)
        }
    }

    fun login(username: String, password: String) {
        if (current.value.busy != null) return
        val normalized = Validation.normalizeUsername(username)
        if (normalized.isEmpty() || password.isEmpty()) {
            current.value = current.value.copy(error = "نام کاربری و رمز رو وارد کن.")
            return
        }
        authenticate(AccountAction.LOGIN) { backend.login(LoginRequest(normalized, password)) }
    }

    fun register(username: String, password: String, displayName: String) {
        if (current.value.busy != null) return
        val normalized = Validation.normalizeUsername(username)
        val name = displayName.trim()
        val issue = Validation.username(normalized) ?: Validation.password(password)
            ?: Validation.displayNameError(name)
        if (issue != null) {
            current.value = current.value.copy(error = issue)
            return
        }
        authenticate(AccountAction.REGISTER) {
            val request=RegisterRequest(normalized,password,name.ifEmpty { null })
            val guest=token?.takeIf { current.value.user?.isGuest == true }
            if (guest==null) backend.register(request) else backend.registerFromGuest(request,guest)
        }
    }

    suspend fun recovery(issue:Boolean,password:String,username:String,code:String):String =
        backend.recovery(if(issue)requireNotNull(token) else null,
            com.navidabbasian.kibord.protocol.RecoveryRequest(password,username.trim(),code.trim())).code

    suspend fun personalBank(owner:String,data:com.navidabbasian.kibord.protocol.PersonalBank):com.navidabbasian.kibord.protocol.PersonalBank {
        check(current.value.user?.id==owner && current.value.user?.isGuest==false)
        val result=try { backend.personal(requireNotNull(token),data) }
        catch(e:ApiFailure) {
            if(e.status==409)throw IllegalStateException("نسخهٔ حساب تغییر کرده. اول نسخهٔ حساب رو دریافت کن.")
            throw e
        }
        check(current.value.user?.id==owner)
        return result
    }

    suspend fun proposeContent(data: com.navidabbasian.kibord.protocol.BankProposal) =
        backend.propose(requireNotNull(token),data)

    suspend fun avatarPhoto(key: String): ByteArray =
        backend.avatarPhoto(requireNotNull(token), key)

    fun changeAvatar(key: String, jpeg: ByteArray?, onSaved: () -> Unit) {
        val currentToken = token ?: return
        val owner = current.value.user?.id ?: return
        runAction(AccountAction.AVATAR) {
            val result = backend.changeAvatar(currentToken, key, jpeg)
            check(result.id==owner)
            current.value = current.value.copy(user=result,busy=null,error=null)
            onSaved()
        }
    }

    fun guest() = authenticate(AccountAction.GUEST) { backend.guest() }

    fun logout() = runAction(AccountAction.LOGOUT) { discard(null) }

    private fun authenticate(action: AccountAction, request: suspend () -> AuthResponse) = runAction(action) {
        val result = request()
        val persisted = withContext(io) {
            try {
                store.save(result.token)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                store.clear()
                false
            }
        }
        token = result.token
        current.value = AccountState(user = result.user, temporary = !persisted)
    }

    private suspend fun discard(message: String?) {
        withContext(io) { store.clear() }
        token = null
        current.value = AccountState(error = message)
    }

    private fun runAction(action: AccountAction, block: suspend () -> Unit) {
        val previous = current.value.copy(availableName = null)
        if (previous.busy != null) return
        current.value = previous.copy(busy = action, error = null)
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                current.value = previous.copy(
                    retryRestore = previous.retryRestore || action == AccountAction.RESTORE,
                    error = when (action) {
                        AccountAction.AVATAR -> when ((e as? ApiFailure)?.status) {
                            400,413,415 -> "عکس قابل استفاده نیست. عکس دیگه‌ای انتخاب کن."
                            401 -> "دوباره وارد حساب شو و بعد عکس رو ذخیره کن."
                            404 -> "تغییر عکس روی این نسخهٔ سرور فعال نیست."
                            else -> e.userMessage()
                        }
                        AccountAction.LOGOUT -> "خروج کامل نشد. دوباره تلاش کن."
                        else -> e.userMessage()
                    }
                )
            }
        }
    }
}

private fun Exception.userMessage() = when (this) {
    is ApiFailure -> when {
        status == 429 -> "تعداد درخواست‌ها زیاده. یک دقیقهٔ دیگه دوباره امتحان کن."
        code == "taken" || status == 409 -> "این نام کاربری قبلاً گرفته شده."
        code == "invalid_credentials" || status == 401 -> "نام کاربری یا رمز اشتباهه."
        code == "bad_username" -> "نام کاربری معتبر نیست."
        code == "bad_password" -> "رمز باید بین ۶ تا ۱۰۰ نویسه باشه."
        else -> "سرور پاسخ درست نداد. کمی بعد دوباره تلاش کن."
    }
    is SSLException -> "اتصال امن برقرار نشد. تاریخ و ساعت گوشی رو بررسی کن."
    is SocketTimeoutException -> "پاسخ سرور طول کشید. دوباره امتحان کن."
    else -> "اتصال به سرور برقرار نشد. اینترنت رو بررسی کن و دوباره امتحان کن."
}
