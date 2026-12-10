package com.moun.app.client.sociallogin

sealed interface SocialCredential {
    data class AuthorizationCode(
        val code: String,
        val redirectUri: String,
        val state: String,
    ) : SocialCredential {
        override fun toString(): String = "AuthorizationCode(redirectUri=$redirectUri)"
    }
}
