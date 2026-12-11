package com.moun.app.api.auth.dto

import jakarta.validation.constraints.NotBlank

class RefreshRequest(
    @field:NotBlank
    val refreshToken: String,
)
