package com.navidabbasian.kibord.online

import com.navidabbasian.kibord.protocol.BankProposal
import com.navidabbasian.kibord.protocol.PersonalBank
import com.navidabbasian.kibord.protocol.RecoveryRequest
import com.navidabbasian.kibord.protocol.RecoveryResult
import com.navidabbasian.kibord.protocol.BankReceipt
import com.navidabbasian.kibord.protocol.AuthResponse
import com.navidabbasian.kibord.protocol.Avatar
import com.navidabbasian.kibord.protocol.AvailabilityResponse
import com.navidabbasian.kibord.protocol.ErrorResponse
import com.navidabbasian.kibord.protocol.LoginRequest
import com.navidabbasian.kibord.protocol.RegisterRequest
import com.navidabbasian.kibord.protocol.UserDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

internal interface OnlineBackend {
    suspend fun usernameAvailable(name: String): Boolean
    suspend fun login(request: LoginRequest): AuthResponse
    suspend fun register(request: RegisterRequest): AuthResponse
    suspend fun registerFromGuest(request: RegisterRequest, token: String): AuthResponse = register(request)
    suspend fun guest(): AuthResponse
    suspend fun me(token: String): UserDto
    suspend fun changeAvatar(token: String, key: String, jpeg: ByteArray?): UserDto = throw ApiFailure(404,null)
    suspend fun recovery(token:String?,data:RecoveryRequest):RecoveryResult = throw ApiFailure(404,null)
    suspend fun personal(token:String,data:PersonalBank):PersonalBank = throw ApiFailure(404,null)
    suspend fun propose(token: String, data: BankProposal): BankReceipt = throw ApiFailure(404,null)
    suspend fun avatarPhoto(token: String, key: String): ByteArray = throw ApiFailure(404,null)
}

internal class ApiFailure(val status: Int, val code: String?) : IOException()

/** تنها ورودی شبکه برای حساب. درخواست حاوی رمز یا توکن به ریدایرکت فرستاده نمی‌شود. */
internal class AccountApi(
    private val open: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
) : OnlineBackend {
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun usernameAvailable(name: String): Boolean {
        val query = URLEncoder.encode(name, "UTF-8")
        return request<AvailabilityResponse>("auth/username-available?u=$query").available
    }

    override suspend fun login(request: LoginRequest) = authenticate("login", json.encodeToString(request))
    override suspend fun register(request: RegisterRequest) = authenticate("register", json.encodeToString(request))
    override suspend fun registerFromGuest(request: RegisterRequest, token: String) =
        authenticate("register", json.encodeToString(request),token)
    override suspend fun guest() = authenticate("guest", "{}")
    override suspend fun me(token: String): UserDto = request("me", token = token)

    override suspend fun changeAvatar(token: String, key: String, jpeg: ByteArray?): UserDto {
        val choice = when {
            jpeg != null -> "photo"
            key.isEmpty() -> "default"
            key in Avatar.presets -> key
            else -> throw ApiFailure(400,"bad_avatar")
        }
        return request("me/avatar/$choice", body=if (jpeg==null) "{}" else null, token=token, jpeg=jpeg)
    }

    override suspend fun recovery(token:String?,data:RecoveryRequest):RecoveryResult =
        request(if(token==null)"auth/recover" else "me/recovery",body=json.encodeToString(data),token=token)
    override suspend fun personal(token:String,data:PersonalBank):PersonalBank =
        request("content/personal",body=json.encodeToString(data),token=token)
    override suspend fun propose(token: String, data: BankProposal): BankReceipt =
        request("content/suggestions",body=json.encodeToString(data),token=token)

    override suspend fun avatarPhoto(token: String, key: String): ByteArray {
        require(Avatar.isPhoto(key))
        return request("avatars/$key", token=token)
    }

    private suspend fun authenticate(action: String, payload: String, token: String? = null): AuthResponse {
        val auth = request<AuthResponse>("auth/$action", body = payload, token=token)
        if (auth.token.isBlank() || auth.user.isGuest != (action == "guest")) throw ApiFailure(0, null)
        return auth
    }

    private suspend inline fun <reified T> request(
        path: String,
        body: String? = null,
        token: String? = null,
        jpeg: ByteArray? = null,
    ): T = withContext(Dispatchers.IO) {
        val connection = open(URL("${Endpoints.api}/api/v1/$path"))
        try {
            connection.apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                useCaches = false
                instanceFollowRedirects = false
                setRequestProperty("Accept", if (T::class==ByteArray::class) "image/jpeg" else "application/json")
                if (token != null) setRequestProperty("Authorization", "Bearer $token")
                if (body != null || jpeg != null) {
                    requestMethod = "POST"
                    doOutput = true
                    val bytes = jpeg ?: requireNotNull(body).toByteArray()
                    setRequestProperty("Content-Type", if (jpeg!=null) "image/jpeg" else "application/json; charset=utf-8")
                    if (jpeg!=null) setFixedLengthStreamingMode(bytes.size)
                    outputStream.use { it.write(bytes) }
                }
            }
            val status = connection.responseCode
            if (status !in 200..299) {
                val error = connection.errorStream?.bufferedReader()?.use { it.readText() }
                val code = try {
                    error?.let { json.decodeFromString<ErrorResponse>(it).code }
                } catch (_: SerializationException) { null }
                throw ApiFailure(status, code)
            }
            if (T::class==ByteArray::class) {
                val out = java.io.ByteArrayOutputStream()
                connection.inputStream.use { input ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (out.size()+count > Avatar.MAX_BYTES) throw ApiFailure(413,"bad_photo")
                        out.write(buffer,0,count)
                    }
                }
                out.toByteArray() as T
            } else json.decodeFromString<T>(connection.inputStream.bufferedReader().use { it.readText() })
        } catch (_: SerializationException) {
            throw ApiFailure(0, null)
        } finally {
            connection.disconnect()
        }
    }
}
