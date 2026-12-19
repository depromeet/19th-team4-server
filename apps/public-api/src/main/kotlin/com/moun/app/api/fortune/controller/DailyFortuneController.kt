package com.moun.app.api.fortune.controller

import com.moun.app.api.common.security.AuthMember
import com.moun.app.api.fortune.service.DailyFortuneService
import com.moun.app.api.fortune.dto.DailyFortuneResponse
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

@Tag(name = "오늘의 운세")
@RestController
class DailyFortuneController(
    private val dailyFortuneService: DailyFortuneService,
) {
    @Operation(
        summary = "오늘의 운세 조회",
        description = "서울 날짜 기준으로 오늘의 운세를 처음 조회할 때 생성한다. 응답 모양은 resultFormat(LLM_V1, ENGINE_V2)이 정하고, " +
            "지금 설정이 아니라 운세를 만든 경로로 정해진다. ENGINE_V2에서 정해지지 않은 값은 null이고 onHold에 경로가 있다.",
    )
    @ApiResponse(responseCode = "200", description = "운세 조회 성공")
    @ApiResponse(
        responseCode = "401",
        description = "MISSING_ACCESS_TOKEN, INVALID_ACCESS_TOKEN",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @ApiResponse(
        responseCode = "404",
        description = "SAJU_PROFILE_NOT_FOUND",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @ApiResponse(
        responseCode = "500",
        description = "INTERNAL_ERROR: 운세 생성 실패(LLM 실패나 시간 초과, 사주 엔진이 요청을 거절했거나 결과를 쓸 수 없음). 다음 요청에서 다시 만든다",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @ApiResponse(
        responseCode = "503",
        description = "FORTUNE_NOT_READY: 사주 엔진이 잠시 응답하지 못했고 저장한 오늘 운세도 없다. 잠시 뒤 다시 요청한다",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @GetMapping("/fortunes/today")
    fun today(@AuthenticationPrincipal authMember: AuthMember): ApiResult<DailyFortuneResponse> =
        ApiResult.ok(DailyFortuneResponse.from(dailyFortuneService.today(authMember.id)))
}
