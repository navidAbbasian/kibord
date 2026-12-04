package com.navidabbasian.kibord.server

import kotlinx.serialization.Serializable
import java.util.UUID

/** کاربر در حافظه‌ی سرور */
data class User(
    val id: UUID,
    val username: String,
    val displayName: String,
    val isGuest: Boolean,
)

/** کاربر + هش رمز (فقط برای ورود) */
data class UserWithHash(val user: User, val passwordHash: String?)

@Serializable data class RegisterRequest(val username: String, val password: String, val displayName: String? = null)
@Serializable data class LoginRequest(val username: String, val password: String)
@Serializable data class UserDto(val id: String, val username: String, val displayName: String, val isGuest: Boolean)
@Serializable data class AuthResponse(val token: String, val user: UserDto)
@Serializable data class ErrorResponse(val error: String, val code: String)
@Serializable data class AvailabilityResponse(val available: Boolean)

fun User.toDto() = UserDto(id.toString(), username, displayName, isGuest)
