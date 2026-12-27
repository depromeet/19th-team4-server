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
) {
    class Kakao(
        @field:NotBlank
        val clientId: String,
        @field:NotBlank
        val clientSecret: String,
        @field:NotBlank
        val adminKey: String,
    )
}
