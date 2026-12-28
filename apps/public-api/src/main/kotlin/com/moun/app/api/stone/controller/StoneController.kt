package com.moun.app.api.stone.controller

import com.moun.app.api.common.security.AuthMember
import com.moun.app.api.stone.dto.StoneDetailResponse
import com.moun.app.api.stone.dto.StoneStackResponse
import com.moun.app.api.stone.service.StoneQueryService
import com.moun.app.api.stone.service.StoneStackService
import com.moun.app.support.web.error.ApiErrorResponse
import com.moun.app.support.web.response.ApiResult
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@Tag(name = "돌탑")
@RestController
@RequestMapping("/stones")
class StoneController(
    private val stackService: StoneStackService,
    private val queryService: StoneQueryService,
) {
    @Operation(
        summary = "받은 돌 쌓기",
        description = "지급 이미지는 유지하고 최초 배치에서 높이와 좌우 위치를 결정한다. " +
            "새 단계에 도달한 요청만 달성값을 받는다. 재요청에는 현재 탑 높이와 달성값 null을 반환한다.",
    )
    @ApiResponse(responseCode = "200", description = "쌓은 돌")
    @ApiResponse(
        responseCode = "400",
        description = "INVALID_INPUT",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @ApiResponse(
        responseCode = "401",
        description = "MISSING_ACCESS_TOKEN, INVALID_ACCESS_TOKEN",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @ApiResponse(
        responseCode = "404",
        description = "STONE_NOT_FOUND",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @PostMapping("/{id}/stack")
    fun stack(
        @PathVariable id: Long,
        @AuthenticationPrincipal authMember: AuthMember,
    ): ApiResult<StoneStackResponse> = ApiResult.ok(stackService.stack(id, authMember.id))

    @Operation(summary = "돌 기록 조회", description = "주춧돌은 놓은 날짜와 소원 내용, 미션돌은 받은 날짜와 개운법 이름 및 실천 기록을 반환한다.")
    @ApiResponse(responseCode = "200", description = "돌 기록")
    @ApiResponse(
        responseCode = "400",
        description = "INVALID_INPUT",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @ApiResponse(
        responseCode = "401",
        description = "MISSING_ACCESS_TOKEN, INVALID_ACCESS_TOKEN",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @ApiResponse(
        responseCode = "404",
        description = "STONE_NOT_FOUND",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @GetMapping("/{id}")
    fun get(
        @PathVariable id: Long,
        @AuthenticationPrincipal authMember: AuthMember,
    ): ApiResult<StoneDetailResponse> = ApiResult.ok(queryService.getDetail(id, authMember.id))
}
