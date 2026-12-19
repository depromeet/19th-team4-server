package com.moun.app.api.saju.analysis.controller

import com.moun.app.api.saju.analysis.dto.SajuAnalysisRequest
import com.moun.app.api.saju.analysis.dto.SajuAnalysisResponse
import com.moun.app.api.saju.analysis.dto.WishSuggestions
import com.moun.app.api.saju.analysis.service.SajuAnalysisService
import com.moun.app.domain.saju.entity.AnalysisStatus
import com.moun.app.support.web.error.ApiErrorResponse
import com.moun.app.support.web.response.ApiResult
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.security.SecurityRequirements
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import jakarta.validation.constraints.Pattern
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@Tag(name = "사주 분석")
@SecurityRequirements
@RestController
@RequestMapping("/saju/analyses")
class SajuAnalysisController(
    private val sajuAnalysisService: SajuAnalysisService,
) {
    @Operation(
        summary = "사주 분석 요청",
        description = "로그인 없이 부른다. 새 requestKey면 분석을 시작하고, 같은 requestKey면 새로 만들지 않고 지금 상태를 준다. " +
            "실패했거나 멈춘 분석은 같은 requestKey로 다시 요청하면 처음 보낸 입력으로 다시 시작한다. " +
            "입력을 바꾸려면 새 requestKey를 만든다.",
    )
    @ApiResponse(responseCode = "202", description = "분석 중(PENDING). GET으로 1~2초마다 조회한다")
    @ApiResponse(responseCode = "200", description = "이미 끝났거나(COMPLETED, resultFormat과 result 포함) 실패함(FAILED)")
    @ApiResponse(
        responseCode = "400",
        description = "INVALID_INPUT: 필수 값이 없거나 형식이 다름, 없는 날짜, 1900년 전이나 오늘 뒤의 생년월일, 양력인데 윤달, 이름이 10자를 넘거나 한글·영문 외 문자가 있음",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @ApiResponse(
        responseCode = "404",
        description = "SAJU_ANALYSIS_NOT_FOUND: 회원이 이미 가져간 분석",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @PostMapping
    fun request(@Valid @RequestBody request: SajuAnalysisRequest): ApiResult<SajuAnalysisResponse> {
        val view = sajuAnalysisService.request(request.requestKey, request.toInput(), request.concernCategory)
        val body = SajuAnalysisResponse.of(view)
        return if (view.status == AnalysisStatus.PENDING) ApiResult.accepted(body) else ApiResult.ok(body)
    }

    @Operation(
        summary = "사주 분석 조회",
        description = "로그인 없이 부른다. 지금 상태와, 끝났으면 결과를 준다. result의 모양은 resultFormat이 정한다: " +
            "LLM_V1은 지금까지의 모양, ENGINE_V2는 사주 엔진 계약을 따른 모양이다. 형식은 지금 설정이 아니라 분석을 만든 경로로 정해진다. " +
            "ENGINE_V2에서 정해지지 않은 값은 null이고 onHold에 경로와 까닭이 있다.",
    )
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @ApiResponse(
        responseCode = "400",
        description = "INVALID_INPUT: requestKey가 UUID 형식이 아님",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @ApiResponse(
        responseCode = "404",
        description = "SAJU_ANALYSIS_NOT_FOUND: 없는 requestKey이거나 회원이 이미 가져간 분석",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @GetMapping("/{requestKey}")
    fun get(
        @PathVariable @Pattern(regexp = SajuAnalysisRequest.REQUEST_KEY_PATTERN) requestKey: String,
    ): ApiResult<SajuAnalysisResponse> = ApiResult.ok(SajuAnalysisResponse.of(sajuAnalysisService.get(requestKey)))

    @Operation(
        summary = "추천 소원 조회",
        description = "로그인 전 분석의 추천 소원. 예전 완료 결과에는 추천이 없을 수 있다. ENGINE_V2 결과의 main은 엔진 추천 소원이고 more는 빈 배열이다.",
    )
    @ApiResponse(responseCode = "200", description = "추천 소원 main(최대 3개, 엔진 문장이 초고면 빠져 더 적을 수 있음), more(ENGINE_V2는 빈 배열). 추천이 없는 결과(예전 결과, 고민 분야 없는 엔진 결과)는 null")
    @ApiResponse(responseCode = "400", description = "INVALID_INPUT: requestKey가 UUID 형식이 아님",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))])
    @ApiResponse(responseCode = "404", description = "SAJU_ANALYSIS_NOT_FOUND: 없는 키이거나 회원이 이미 가져간 분석",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))])
    @ApiResponse(responseCode = "409", description = "SAJU_ANALYSIS_NOT_COMPLETED: 분석이 완료되지 않음",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))])
    @GetMapping("/{requestKey}/wish-suggestions")
    fun wishSuggestions(
        @PathVariable @Pattern(regexp = SajuAnalysisRequest.REQUEST_KEY_PATTERN) requestKey: String,
    ): ApiResult<WishSuggestions?> = ApiResult.ok(sajuAnalysisService.wishSuggestions(requestKey))
}
