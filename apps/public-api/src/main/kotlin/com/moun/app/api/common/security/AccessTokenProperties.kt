package com.moun.app.api.common.security

import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.NotBlank
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.validation.annotation.Validated
import java.time.Duration
import java.util.Base64

@ConfigurationProperties("auth.access-token")
@Validated
class AccessTokenProperties(
    @field:NotBlank
    val secret: String,
    val ttl: Duration,
) {
    val key: ByteArray
        get() = Base64.getDecoder().decode(secret)

    // secret에 직접 제약을 걸면 기동 실패 리포트에 값이 찍혀서 형식과 길이는 따로 검사한다(빈 값은 @NotBlank가 알린다)
    @get:AssertTrue(message = "Base64로 인코딩한 256비트 이상의 값이어야 한다")
    val isSecretValid: Boolean
        get() = secret.isBlank() || runCatching { key.size >= MIN_KEY_BYTES }.getOrDefault(false)

    override fun toString(): String = "AccessTokenProperties(ttl=$ttl)"

    private companion object {
        const val MIN_KEY_BYTES = 32
    }
}
