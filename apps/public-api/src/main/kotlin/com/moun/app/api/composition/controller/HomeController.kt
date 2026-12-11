package com.moun.app.api.composition.controller

import com.moun.app.api.common.security.AuthMember
import com.moun.app.api.composition.dto.HomeResponse
import com.moun.app.api.composition.service.HomeService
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

@Tag(name = "홈")
@RestController
class HomeController(private val homeService: HomeService) {
    @Operation(
        summary = "홈 조회",
        description = "빌고 있는 소원과 돌 목록, 오늘의 개운법 요약을 조회합니다. " +
            "오늘의 개운법이 없으면 주춧돌 오행을 바탕으로 생성하고, 이미 있으면 저장된 요약을 반환합니다.",
    )
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @ApiResponse(
        responseCode = "401",
        description = "MISSING_ACCESS_TOKEN 또는 INVALID_ACCESS_TOKEN",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @ApiResponse(
        responseCode = "404",
        description = "WISH_NOT_FOUND 또는 MISSION_NOT_FOUND",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @ApiResponse(
        responseCode = "500",
        description = "INTERNAL_ERROR: 오늘의 개운법 생성 실패",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @GetMapping("/home")
    fun get(@AuthenticationPrincipal authMember: AuthMember): ApiResult<HomeResponse> =
        ApiResult.ok(homeService.get(authMember.id))
}
