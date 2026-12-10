package com.moun.app.client.sociallogin.config

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.validation.annotation.Validated

@ConfigurationProperties("social-login")
@Validated
internal class SocialLoginProperties(
    @field:Valid
    val kakao: Kakao,
    @field:Valid
    val naver: Naver,
    @field:Valid
    val apple: Apple,
) {
    class Kakao(
        @field:NotBlank
        val clientId: String,
        @field:NotBlank
        val clientSecret: String,
    )

    class Naver(
        @field:NotBlank
        val clientId: String,
        @field:NotBlank
        val clientSecret: String,
    )

    class Apple(
        @field:NotBlank
        val clientId: String,
        @field:NotBlank
        val teamId: String,
        @field:NotBlank
        val keyId: String,
        @field:NotBlank
        val privateKey: String,
    )
}
