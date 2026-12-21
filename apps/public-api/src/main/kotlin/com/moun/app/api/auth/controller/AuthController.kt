package com.moun.app.api.auth.controller

import com.moun.app.api.auth.dto.LoginRequest
import com.moun.app.api.auth.dto.LogoutRequest
import com.moun.app.api.auth.dto.RefreshRequest
import com.moun.app.api.auth.dto.TokenResponse
import com.moun.app.api.auth.service.AuthService
import com.moun.app.support.web.response.ApiResult
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/auth")
class AuthController(
    private val authService: AuthService,
) : AuthApiDocs {
    @PostMapping("/login")
    override fun login(@Valid @RequestBody request: LoginRequest): ApiResult<TokenResponse> =
        ApiResult.ok(authService.login(request))

    @PostMapping("/refresh")
    override fun refresh(@Valid @RequestBody request: RefreshRequest): ApiResult<TokenResponse> =
        ApiResult.ok(authService.refresh(request))

    @PostMapping("/logout")
    override fun logout(@Valid @RequestBody request: LogoutRequest): ApiResult<Unit> {
        authService.logout(request)
        return ApiResult.ok()
    }
}
