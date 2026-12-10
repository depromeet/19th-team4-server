package com.moun.app.client.sociallogin

import org.junit.jupiter.api.Test
import kotlin.test.assertFalse

class SocialCredentialTest {
    @Test
    fun `문자열로 바꿔도 인가 코드와 state는 드러나지 않는다`() {
        val credential = SocialCredential.AuthorizationCode("secret-code", "https://app.example.com/callback", "secret-state")

        val text = credential.toString()

        assertFalse("secret-code" in text)
        assertFalse("secret-state" in text)
    }
}
