package com.moun.app.api.composition.onboarding

import com.moun.app.api.common.security.AuthMember
import com.moun.app.support.web.error.ApiErrorResponse
import com.moun.app.support.web.response.ApiResult
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

@Tag(name = "온보딩")
@RestController
class OnboardingController(private val service: OnboardingService) {
    @Operation(summary = "내 온보딩 상태 조회")
    @ApiResponse(responseCode = "200", description = "사주 프로필과 활성 소원 존재 여부")
    @ApiResponse(
        responseCode = "401",
        description = "MISSING_ACCESS_TOKEN 또는 INVALID_ACCESS_TOKEN",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @GetMapping("/me/onboarding")
    fun read(@AuthenticationPrincipal authMember: AuthMember): ApiResult<OnboardingStatus> =
        ApiResult.ok(service.read(authMember.id))
}
