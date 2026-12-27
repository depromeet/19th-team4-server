package com.moun.app.client.sociallogin

interface SocialLoginClient {
    val provider: SocialProvider

    fun authenticate(credential: SocialCredential): SocialUser

    fun unlink(providerUserId: String)
}
