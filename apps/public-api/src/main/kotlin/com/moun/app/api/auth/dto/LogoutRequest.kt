package com.moun.app.api.auth.dto

import jakarta.validation.constraints.NotBlank

class LogoutRequest(
    @field:NotBlank
    val refreshToken: String,
)
