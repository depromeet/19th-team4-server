package com.moun.app.client.sociallogin.error

import com.moun.app.client.sociallogin.SocialProvider

class InvalidSocialCredentialException(
    val provider: SocialProvider,
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)
