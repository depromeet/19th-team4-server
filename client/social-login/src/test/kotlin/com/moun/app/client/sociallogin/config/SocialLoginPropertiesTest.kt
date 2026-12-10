package com.moun.app.client.sociallogin.config

import org.junit.jupiter.api.Test
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.context.properties.bind.validation.BindValidationException
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.validation.FieldError
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

class SocialLoginPropertiesTest {
    private val runner = ApplicationContextRunner().withUserConfiguration(Config::class.java)

    @Test
    fun `값이 빈 설정이 있으면 앱이 뜨지 않는다`() {
        runner.withPropertyValues(
            "social-login.kakao.client-id=kakao-client-id",
            "social-login.kakao.client-secret=",
            "social-login.naver.client-id=naver-client-id",
            "social-login.naver.client-secret=naver-client-secret",
            "social-login.apple.client-id=apple-client-id",
            "social-login.apple.team-id=apple-team-id",
            "social-login.apple.key-id=apple-key-id",
            "social-login.apple.private-key=",
        ).run { context ->
            val failure = assertNotNull(context.startupFailure)
            val cause = assertIs<BindValidationException>(generateSequence(failure) { it.cause }.last())
            assertEquals(setOf("kakao.clientSecret", "apple.privateKey"), cause.validationErrors.allErrors.map { (it as FieldError).field }.toSet())
        }
    }

    @EnableConfigurationProperties(SocialLoginProperties::class)
    class Config
}
