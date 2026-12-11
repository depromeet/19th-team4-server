package com.moun.app.api.auth.service

import org.springframework.stereotype.Component
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.LocalDateTime
import java.util.Base64
import java.util.HexFormat

@Component
class RefreshTokenIssuer(
    private val properties: RefreshTokenProperties,
) {
    private val random = SecureRandom()

    fun issue(now: LocalDateTime): IssuedRefreshToken {
        val value = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(TOKEN_BYTES).also(random::nextBytes))
        return IssuedRefreshToken(value, hash(value), now.plus(properties.ttl))
    }

    fun hash(value: String): String =
        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.toByteArray()))

    private companion object {
        const val TOKEN_BYTES = 32
    }
}

class IssuedRefreshToken(
    val value: String,
    val hash: String,
    val expiresAt: LocalDateTime,
)
