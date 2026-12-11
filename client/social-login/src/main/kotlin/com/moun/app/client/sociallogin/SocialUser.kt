package com.moun.app.client.sociallogin

data class SocialUser(
    val provider: SocialProvider,
    val providerUserId: String,
)
