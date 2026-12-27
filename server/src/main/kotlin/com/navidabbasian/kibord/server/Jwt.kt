package com.navidabbasian.kibord.server

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.interfaces.JWTVerifier
import java.util.Date
import java.util.UUID

class JwtService(private val config: ServerConfig) {
    private val algorithm = Algorithm.HMAC256(config.jwtSecret)

    val verifier: JWTVerifier = JWT.require(algorithm).withIssuer(config.jwtIssuer).build()

    fun issue(user: User): String {
        val now = System.currentTimeMillis()
        return JWT.create()
            .withIssuer(config.jwtIssuer)
            .withSubject(user.id.toString())
            .withClaim("version",user.authVersion)
            .withClaim("un", user.username)
            .withClaim("guest", user.isGuest)
            .withIssuedAt(Date(now))
            .withExpiresAt(Date(now + config.tokenDays * 24 * 3600 * 1000))
            .sign(algorithm)
    }

    /** شناسه‌ی کاربر از توکن معتبر، یا تهی */
    fun userIdOf(token: String): UUID? = runCatching {
        UUID.fromString(verifier.verify(token).subject)
    }.getOrNull()
}
