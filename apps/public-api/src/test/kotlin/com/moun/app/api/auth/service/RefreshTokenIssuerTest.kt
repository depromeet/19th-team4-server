package com.moun.app.api.auth.service

import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.LocalDateTime
import java.util.Base64
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class RefreshTokenIssuerTest {
    private val issuer = RefreshTokenIssuer(RefreshTokenProperties(Duration.ofDays(14)))

    @Test
    fun `256비트 난수를 Base64URL로 주고 SHA-256 해시와 만료 시각을 함께 준다`() {
        val now = LocalDateTime.of(2026, 12, 10, 12, 0)

        val token = issuer.issue(now)

        assertEquals(32, Base64.getUrlDecoder().decode(token.value).size)
        assertEquals(issuer.hash(token.value), token.hash)
        assertEquals(64, token.hash.length)
        assertEquals(now.plusDays(14), token.expiresAt)
    }

    @Test
    fun `발급할 때마다 다른 값이다`() {
        val now = LocalDateTime.now()

        assertNotEquals(issuer.issue(now).value, issuer.issue(now).value)
    }
}
