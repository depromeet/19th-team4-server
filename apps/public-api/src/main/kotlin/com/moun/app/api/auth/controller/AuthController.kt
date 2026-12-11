package com.moun.app.api.auth.controller

import com.moun.app.api.auth.dto.LoginRequest
import com.moun.app.api.auth.dto.LogoutRequest
import com.moun.app.api.auth.dto.RefreshRequest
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

    @Operation(summary = "토큰 재발급", description = "Access Token과 Refresh Token을 새로 받는다. 보낸 Refresh Token은 더 쓸 수 없다.")
    @ApiResponse(responseCode = "200", description = "재발급 성공")
    @ApiResponse(
        responseCode = "400",
        description = "INVALID_INPUT: refreshToken이 없음",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @ApiResponse(
        responseCode = "401",
        description = "AUTH_REFRESH_TOKEN_INVALID: 없거나 만료됐거나 이미 재발급에 쓴 Refresh Token",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @PostMapping("/refresh")
    fun refresh(@Valid @RequestBody request: RefreshRequest): ApiResult<TokenResponse> =
        ApiResult.ok(authService.refresh(request))

    @Operation(summary = "로그아웃", description = "보낸 Refresh Token을 지운다. 없는 토큰이어도 성공으로 응답한다.")
    @ApiResponse(responseCode = "200", description = "로그아웃 성공, data는 null")
    @ApiResponse(
        responseCode = "400",
        description = "INVALID_INPUT: refreshToken이 없음",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @PostMapping("/logout")
    fun logout(@Valid @RequestBody request: LogoutRequest): ApiResult<Unit> {
        authService.logout(request)
        return ApiResult.ok()
    }
}
