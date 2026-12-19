package com.moun.app.api.saju.profile.controller

import com.moun.app.api.common.security.AuthMember
import com.moun.app.api.saju.analysis.dto.SajuAnalysisRequest
import com.moun.app.api.saju.analysis.dto.SajuAnalysisResponse
import com.moun.app.api.saju.profile.dto.SajuClaimRequest
import com.moun.app.api.saju.profile.dto.SajuProfileResponse
import com.moun.app.api.saju.profile.service.SajuProfileReader
import com.moun.app.api.saju.profile.service.SajuProfileService
import com.moun.app.domain.saju.entity.AnalysisStatus
import com.moun.app.support.web.error.ApiErrorResponse
import com.moun.app.support.web.response.ApiResult
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@Tag(name = "내 사주")
@RestController
@RequestMapping("/me/saju")
class SajuProfileController(
    private val service: SajuProfileService,
    private val reader: SajuProfileReader,
) {
    @Operation(summary = "로그인 전 분석 가져오기", description = "같은 회원이 가져온 키로 다시 요청하면 성공한다.")
    @ApiResponse(responseCode = "201", description = "사주 정보")
    @ApiResponse(responseCode = "400", description = "INVALID_INPUT",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))])
    @ApiResponse(responseCode = "401", description = "MISSING_ACCESS_TOKEN 또는 INVALID_ACCESS_TOKEN",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))])
    @ApiResponse(responseCode = "404", description = "SAJU_ANALYSIS_NOT_FOUND",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))])
    @ApiResponse(responseCode = "409",
        description = "SAJU_ANALYSIS_ALREADY_CLAIMED, SAJU_ANALYSIS_NOT_COMPLETED 또는 SAJU_PROFILE_ALREADY_EXISTS",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))])
    @PostMapping
    fun claim(
        @AuthenticationPrincipal authMember: AuthMember,
        @Valid @RequestBody request: SajuClaimRequest,
    ): ApiResult<SajuProfileResponse> = ApiResult.created(SajuProfileResponse.of(service.claim(authMember.id, request.requestKey)))

    @Operation(summary = "사주 정보 수정", description = "새 분석을 요청한다. 같은 키로 분석 상태를 확인하거나 최신 수정의 실패를 재시도한다.")
    @ApiResponse(responseCode = "202", description = "수정 분석 진행 중")
    @ApiResponse(responseCode = "200", description = "수정 분석 완료 또는 실패")
    @ApiResponse(responseCode = "400", description = "INVALID_INPUT",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))])
    @ApiResponse(responseCode = "401", description = "MISSING_ACCESS_TOKEN 또는 INVALID_ACCESS_TOKEN",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))])
    @ApiResponse(responseCode = "404", description = "SAJU_PROFILE_NOT_FOUND 또는 SAJU_ANALYSIS_NOT_FOUND",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))])
    @PutMapping
    fun edit(
        @AuthenticationPrincipal authMember: AuthMember,
        @Valid @RequestBody request: SajuAnalysisRequest,
    ): ApiResult<SajuAnalysisResponse> {
        val view = service.edit(authMember.id, request.requestKey, request.toInput(), request.concernCategory)
        val response = SajuAnalysisResponse.of(view)
        return if (view.status == AnalysisStatus.PENDING) ApiResult.accepted(response) else ApiResult.ok(response)
    }

    @Operation(summary = "내 사주 분석 조회", description = "현재 적용된 완료 분석을 조회한다.")
    @ApiResponse(responseCode = "200", description = "현재 적용된 분석의 요청 키, COMPLETED 상태와 결과")
    @ApiResponse(responseCode = "401", description = "MISSING_ACCESS_TOKEN 또는 INVALID_ACCESS_TOKEN",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))])
    @ApiResponse(responseCode = "404", description = "SAJU_PROFILE_NOT_FOUND",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))])
    @GetMapping("/analysis")
    fun get(@AuthenticationPrincipal authMember: AuthMember): ApiResult<SajuAnalysisResponse> {
        val profile = reader.requireByMemberId(authMember.id)
        return ApiResult.ok(SajuAnalysisResponse(profile.requestKey, AnalysisStatus.COMPLETED, profile.resultFormat, profile.result))
    }
}
