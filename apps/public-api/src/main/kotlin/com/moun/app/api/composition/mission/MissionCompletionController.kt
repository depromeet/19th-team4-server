package com.moun.app.api.composition.mission

import com.moun.app.api.common.security.AuthMember
import com.moun.app.api.stone.dto.StoneResponse
import com.moun.app.support.web.response.ApiResult
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse
import jakarta.validation.Valid
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

@RestController
class MissionCompletionController(private val completion: MissionCompletionService) {
    @Operation(summary = "오늘의 개운법 실천 완료")
    @ApiResponse(responseCode = "200", description = "받은 미션돌")
    @ApiResponse(responseCode = "400", description = "INVALID_INPUT")
    @ApiResponse(responseCode = "404", description = "MISSION_NOT_FOUND, STONE_NOT_FOUND")
    @ApiResponse(responseCode = "409", description = "MISSION_NOT_TODAY, MISSION_COMPLETE_NOT_ALLOWED")
    @ApiResponse(responseCode = "500", description = "INTERNAL_ERROR")
    @PostMapping("/daily-missions/{id}/complete")
    fun complete(
        @AuthenticationPrincipal authMember: AuthMember,
        @PathVariable id: Long,
        @Valid @RequestBody(required = false) request: CompleteMissionRequest?,
    ): ApiResult<StoneResponse> = ApiResult.ok(completion.complete(authMember.id, id, request?.record))
}

data class CompleteMissionRequest(
    @field:Size(min = 1, max = 50)
    @field:Pattern(regexp = "(?Us).*\\S.*")
    val record: String? = null,
)
