package com.navidabbasian.kibord.online

import com.navidabbasian.kibord.protocol.AuthResponse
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
import javax.net.ssl.HttpsURLConnection

internal interface OnlineBackend {
    suspend fun usernameAvailable(name: String): Boolean
    suspend fun login(request: LoginRequest): AuthResponse
    suspend fun register(request: RegisterRequest): AuthResponse
    suspend fun registerFromGuest(request: RegisterRequest, token: String): AuthResponse = register(request)
    suspend fun guest(): AuthResponse
    suspend fun me(token: String): UserDto
}

internal class ApiFailure(val status: Int, val code: String?) : IOException()

/** تنها ورودی شبکه برای حساب. درخواست حاوی رمز یا توکن به ریدایرکت فرستاده نمی‌شود. */
internal class AccountApi(
    private val open: (URL) -> HttpURLConnection = { it.openConnection() as HttpsURLConnection },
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

    private suspend fun authenticate(action: String, payload: String, token: String? = null): AuthResponse {
        val auth = request<AuthResponse>("auth/$action", body = payload, token=token)
        if (auth.token.isBlank() || auth.user.isGuest != (action == "guest")) throw ApiFailure(0, null)
        return auth
    }

    private suspend inline fun <reified T> request(
        path: String,
        body: String? = null,
        token: String? = null,
    ): T = withContext(Dispatchers.IO) {
        val connection = open(URL("https://play.filamid.ir/api/v1/$path"))
        try {
            connection.apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                useCaches = false
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/json")
                if (token != null) setRequestProperty("Authorization", "Bearer $token")
                if (body != null) {
                    requestMethod = "POST"
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    outputStream.use { it.write(body.toByteArray()) }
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
            json.decodeFromString<T>(connection.inputStream.bufferedReader().use { it.readText() })
        } catch (_: SerializationException) {
            throw ApiFailure(0, null)
        } finally {
            connection.disconnect()
        }
    }
}
