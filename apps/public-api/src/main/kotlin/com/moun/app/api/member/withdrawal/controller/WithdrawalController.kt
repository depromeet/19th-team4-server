package com.moun.app.api.member.withdrawal.controller

import com.moun.app.api.common.security.AuthMember
import com.moun.app.api.member.withdrawal.dto.WithdrawalRequest
import com.moun.app.api.member.withdrawal.service.WithdrawalService
import com.moun.app.support.web.error.ApiErrorResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@Tag(name = "회원")
@RestController
class WithdrawalController(
    private val withdrawalService: WithdrawalService,
) {
    @Operation(
        summary = "회원 탈퇴",
        description = "가입한 소셜 계정으로 다시 로그인해 받은 인가 코드를 보냅니다. " +
            "소셜 계정 연결을 해제하고 회원의 모든 기록을 지우며 되돌릴 수 없습니다. " +
            "실패하면 계정과 기록은 그대로이고, 인가 코드는 한 번만 쓸 수 있으므로 소셜 로그인부터 다시 해야 합니다.",
    )
    @ApiResponse(responseCode = "204", description = "탈퇴 성공. 응답 body가 없고, 기존 Access Token과 Refresh Token은 더 쓸 수 없음")
    @ApiResponse(
        responseCode = "400",
        description = "INVALID_INPUT: 필수 값이 없거나 지원하지 않는 provider, AUTH_SOCIAL_CODE_REJECTED: 벤더가 인가 코드를 거절함",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @ApiResponse(
        responseCode = "401",
        description = "MISSING_ACCESS_TOKEN 또는 INVALID_ACCESS_TOKEN",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @ApiResponse(
        responseCode = "403",
        description = "AUTH_SOCIAL_ACCOUNT_MISMATCH: 가입한 소셜 계정과 다른 계정으로 로그인함",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @ApiResponse(
        responseCode = "503",
        description = "AUTH_SOCIAL_UNLINK_FAILED: 벤더 장애나 응답 지연으로 연결을 해제하지 못함",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun withdraw(@AuthenticationPrincipal authMember: AuthMember, @Valid @RequestBody request: WithdrawalRequest) {
        withdrawalService.withdraw(authMember.id, request)
    }
}
