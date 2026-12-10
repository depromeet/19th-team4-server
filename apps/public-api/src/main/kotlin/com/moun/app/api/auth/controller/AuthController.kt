package com.moun.app.api.auth.controller

import com.moun.app.api.auth.dto.LoginRequest
import com.moun.app.api.auth.dto.TokenResponse
import com.moun.app.api.auth.service.AuthService
import com.moun.app.support.web.error.ApiErrorResponse
import com.moun.app.support.web.response.ApiResult
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.security.SecurityRequirements
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@Tag(name = "인증")
@SecurityRequirements
@RestController
@RequestMapping("/auth")
class AuthController(
    private val authService: AuthService,
) {
    @Operation(summary = "소셜 로그인", description = "처음 로그인하는 계정이면 회원을 만든다.")
    @ApiResponse(responseCode = "200", description = "로그인 성공")
    @ApiResponse(
        responseCode = "400",
        description = "INVALID_INPUT: 필수 값이 없거나 지원하지 않는 provider",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @ApiResponse(
        responseCode = "401",
        description = "AUTH_SOCIAL_LOGIN_FAILED: 벤더가 인가 코드를 거절함",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @ApiResponse(
        responseCode = "500",
        description = "INTERNAL_ERROR: 벤더 서버 장애나 응답 지연",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @PostMapping("/login")
    fun login(@Valid @RequestBody request: LoginRequest): ApiResult<TokenResponse> =
        ApiResult.ok(authService.login(request))
}
