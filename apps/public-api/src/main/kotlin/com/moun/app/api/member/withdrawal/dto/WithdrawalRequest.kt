package com.moun.app.api.member.withdrawal.dto

import com.moun.app.client.sociallogin.SocialProvider
import jakarta.validation.constraints.NotBlank

class WithdrawalRequest(
    val provider: SocialProvider,
    @field:NotBlank
    val code: String,
    @field:NotBlank
    val redirectUri: String,
    @field:NotBlank
    val state: String,
)
