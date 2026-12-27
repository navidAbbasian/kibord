package com.navidabbasian.kibord.protocol

import kotlinx.serialization.Serializable

@Serializable data class RegisterRequest(val username: String, val password: String, val displayName: String? = null)
@Serializable data class LoginRequest(val username: String, val password: String)
@Serializable data class UserDto(val id: String, val username: String, val displayName: String, val isGuest: Boolean, val avatar: String = "")
@Serializable data class AuthResponse(val token: String, val user: UserDto)
@Serializable data class ErrorResponse(val error: String, val code: String)
@Serializable data class AvailabilityResponse(val available: Boolean)

@Serializable data class RecoveryRequest(val password:String,val username:String="",val code:String="")
@Serializable data class RecoveryResult(val code:String="")
