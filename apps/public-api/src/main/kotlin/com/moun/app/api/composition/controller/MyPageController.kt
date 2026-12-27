package com.moun.app.api.composition.controller

import com.moun.app.api.common.security.AuthMember
import com.moun.app.api.composition.dto.MyPageResponse
import com.moun.app.api.composition.service.MyPageService
import com.moun.app.api.composition.service.WithdrawalService
import com.moun.app.support.web.error.ApiErrorResponse
import com.moun.app.support.web.response.ApiResult
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@Tag(name = "마이페이지")
@RestController
class MyPageController(
    private val myPageService: MyPageService,
    private val withdrawalService: WithdrawalService,
) {
    @Operation(summary = "마이페이지 조회", description = "내 사주 정보와 쌓은 돌, 이룬 소원, 가장 긴 연속 기록을 조회합니다.")
    @ApiResponse(responseCode = "200", description = "조회 성공. 등록한 사주 정보가 없으면 saju는 null")
    @ApiResponse(
        responseCode = "401",
        description = "MISSING_ACCESS_TOKEN 또는 INVALID_ACCESS_TOKEN",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @GetMapping("/me")
    fun get(@AuthenticationPrincipal authMember: AuthMember): ApiResult<MyPageResponse> =
        ApiResult.ok(myPageService.get(authMember.id))

    @Operation(summary = "회원 탈퇴", operationId = "deleteMe")
    @ApiResponse(responseCode = "204", description = "탈퇴 완료")
    @ApiResponse(
        responseCode = "401",
        description = "MISSING_ACCESS_TOKEN 또는 INVALID_ACCESS_TOKEN",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteMe(@AuthenticationPrincipal authMember: AuthMember) {
        withdrawalService.withdraw(authMember.id)
    }
}
