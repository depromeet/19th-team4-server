package com.moun.app.api.auth

import com.moun.app.client.sociallogin.SocialCredential
import com.moun.app.client.sociallogin.SocialLoginClient
import com.moun.app.client.sociallogin.SocialProvider
import com.moun.app.client.sociallogin.SocialUser

class FakeSocialLoginClient(
    override val provider: SocialProvider,
) : SocialLoginClient {
    var providerUserId = DEFAULT_USER_ID
    val unlinked = mutableListOf<String>()
    var failure: RuntimeException? = null

    override fun authenticate(credential: SocialCredential): SocialUser {
        failure?.let { throw it }
        return SocialUser(provider, providerUserId)
    }

    override fun unlink(providerUserId: String) {
        failure?.let { throw it }
        unlinked.add(providerUserId)
    }

    fun reset() {
        unlinked.clear()
        providerUserId = DEFAULT_USER_ID
        failure = null
    }

    private companion object {
        const val DEFAULT_USER_ID = "user-1"
    }
}
