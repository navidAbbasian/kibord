package com.navidabbasian.kibord.server

import com.navidabbasian.kibord.protocol.UserDto
import java.util.UUID

/** کاربر در حافظه‌ی سرور */
data class User(
    val id: UUID,
    val username: String,
    val displayName: String,
    val isGuest: Boolean,
    val avatar: String = "",
    val authVersion:Int = 0,
)

/** کاربر + هش رمز (فقط برای ورود) */
data class UserWithHash(val user: User, val passwordHash: String?)

fun User.toDto() = UserDto(id.toString(), username, displayName, isGuest, avatar)
