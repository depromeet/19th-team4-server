package com.moun.app.api.auth.dto

import com.moun.app.client.sociallogin.SocialProvider
import jakarta.validation.constraints.NotBlank

class LoginRequest(
    val provider: SocialProvider,
    @field:NotBlank
    val code: String,
    @field:NotBlank
    val redirectUri: String,
    @field:NotBlank
    val state: String,
)
