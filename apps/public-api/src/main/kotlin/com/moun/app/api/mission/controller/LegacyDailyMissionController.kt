package com.moun.app.api.mission.controller

import com.moun.app.api.common.security.AuthMember
import com.moun.app.api.mission.dto.LegacyDailyMissionResponse
import com.moun.app.api.mission.dto.DailyMissionResponse
import com.moun.app.api.mission.service.DailyMissionService
import com.moun.app.support.web.response.ApiResult
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = ["mission.pool-enabled"], havingValue = "false", matchIfMissing = true)
@RestController
@RequestMapping("/daily-missions")
class LegacyDailyMissionController(private val missions: DailyMissionService) {
    @Operation(summary = "오늘의 개운법 상세")
    @ApiResponse(responseCode = "200", description = "오늘의 개운법과 설명")
    @ApiResponse(responseCode = "404", description = "WISH_NOT_FOUND, SAJU_PROFILE_NOT_FOUND")
    @ApiResponse(responseCode = "500", description = "INTERNAL_ERROR")
    @ApiResponse(responseCode = "503", description = FORTUNE_NOT_READY)
    @GetMapping("/today")
    fun today(@AuthenticationPrincipal authMember: AuthMember): ApiResult<LegacyDailyMissionResponse> =
        ApiResult.ok(missions.getToday(authMember.id).legacy())

    @Operation(summary = "오늘의 개운법 다시 뽑기")
    @ApiResponse(responseCode = "200", description = "다시 뽑은 개운법과 설명")
    @ApiResponse(responseCode = "404", description = "MISSION_NOT_FOUND, WISH_NOT_FOUND, SAJU_PROFILE_NOT_FOUND")
    @ApiResponse(responseCode = "409", description = "MISSION_NOT_TODAY, MISSION_REDRAW_NOT_ALLOWED")
    @ApiResponse(responseCode = "500", description = "INTERNAL_ERROR")
    @ApiResponse(responseCode = "503", description = FORTUNE_NOT_READY)
    @PostMapping("/{id}/redraw")
    fun redraw(@AuthenticationPrincipal authMember: AuthMember, @PathVariable id: Long): ApiResult<LegacyDailyMissionResponse> =
        ApiResult.ok(missions.redraw(authMember.id, id).legacy())

    private companion object {
        // 개운법 설명을 처음 만들 때 그날 운세가 필요해서 운세를 만들지 못하면 같은 오류가 난다
        const val FORTUNE_NOT_READY = "FORTUNE_NOT_READY: 설명을 처음 만들 때 사주 엔진이 잠시 응답하지 못했고 저장한 오늘 운세도 없다. 잠시 뒤 다시 요청한다"
    }
}

private fun DailyMissionResponse.legacy() = LegacyDailyMissionResponse(
    id, mission.name, missionDate, status, drawNo, remainingRedraws, mission.element,
    mission.description, mission.durationMinutes, mission.recommendedTime, mission.illustrationUrl,
    sajuReason.text, checkNotNull(wishReason.text),
)
