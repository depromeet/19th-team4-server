package com.moun.app.client.sociallogin

import org.junit.jupiter.api.Test
import kotlin.test.assertContains
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class SocialLoginClientsTest {
    @Test
    fun `벤더에 맞는 구현체를 돌려준다`() {
        val kakao = FakeClient(SocialProvider.KAKAO)
        val clients = SocialLoginClients(SocialProvider.entries.filter { it != SocialProvider.KAKAO }.map(::FakeClient) + kakao)

        assertSame(kakao, clients.get(SocialProvider.KAKAO))
    }

    @Test
    fun `구현체가 없는 벤더가 있으면 만들 수 없다`() {
        val error = assertFailsWith<IllegalArgumentException> {
            SocialLoginClients(SocialProvider.entries.filter { it != SocialProvider.KAKAO }.map(::FakeClient))
        }

        assertContains(error.message!!, "KAKAO")
    }

    @Test
    fun `한 벤더에 구현체가 둘이면 만들 수 없다`() {
        val error = assertFailsWith<IllegalArgumentException> {
            SocialLoginClients(SocialProvider.entries.map(::FakeClient) + FakeClient(SocialProvider.KAKAO))
        }

        assertContains(error.message!!, "KAKAO")
    }

    private class FakeClient(override val provider: SocialProvider) : SocialLoginClient {
        override fun authenticate(credential: SocialCredential) = SocialUser(provider, "id")

        override fun unlink(credential: SocialCredential, providerUserId: String) = Unit
    }
}
