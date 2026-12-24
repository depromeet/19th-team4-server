package com.moun.app.api.mission.controller

import com.moun.app.api.common.security.AuthMember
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

@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = ["mission.pool-enabled"], havingValue = "true")
@RestController
@RequestMapping("/daily-missions")
class DailyMissionController(private val missions: DailyMissionService) {
    @Operation(summary = "오늘의 개운법 상세")
    @ApiResponse(responseCode = "200", description = "오늘의 개운법과 설명")
    @ApiResponse(responseCode = "404", description = "WISH_NOT_FOUND")
    @ApiResponse(responseCode = "500", description = "INTERNAL_ERROR")
    @GetMapping("/today")
    fun today(@AuthenticationPrincipal authMember: AuthMember): ApiResult<DailyMissionResponse> =
        ApiResult.ok(missions.getToday(authMember.id))

    @Operation(summary = "오늘의 개운법 다시 뽑기")
    @ApiResponse(responseCode = "200", description = "다시 뽑은 개운법과 설명")
    @ApiResponse(responseCode = "404", description = "MISSION_NOT_FOUND, WISH_NOT_FOUND")
    @ApiResponse(responseCode = "409", description = "MISSION_NOT_TODAY, MISSION_REDRAW_NOT_ALLOWED")
    @ApiResponse(responseCode = "500", description = "INTERNAL_ERROR")
    @PostMapping("/{id}/redraw")
    fun redraw(@AuthenticationPrincipal authMember: AuthMember, @PathVariable id: Long): ApiResult<DailyMissionResponse> =
        ApiResult.ok(missions.redraw(authMember.id, id))
}
