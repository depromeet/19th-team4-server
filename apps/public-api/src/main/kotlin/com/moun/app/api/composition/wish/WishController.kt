package com.moun.app.api.composition.wish

import com.moun.app.api.common.security.AuthMember
import com.moun.app.support.web.error.ApiErrorResponse
import com.moun.app.support.web.response.ApiResult
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

@Tag(name = "소원")
@RestController
class WishController(private val service: WishCreationService) {
    @Operation(
        summary = "소원 정하기",
        description = "소원과 주춧돌을 반환한다. 같은 내용으로 다시 요청하면 기존 소원과 주춧돌을 반환한다.",
    )
    @ApiResponse(responseCode = "201", description = "소원과 주춧돌")
    @ApiResponse(
        responseCode = "400",
        description = "INVALID_INPUT",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @ApiResponse(
        responseCode = "401",
        description = "MISSING_ACCESS_TOKEN 또는 INVALID_ACCESS_TOKEN",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @ApiResponse(
        responseCode = "404",
        description = "SAJU_PROFILE_NOT_FOUND 또는 STONE_NOT_FOUND",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @ApiResponse(
        responseCode = "409",
        description = "WISH_ALREADY_EXISTS",
        content = [Content(schema = Schema(implementation = ApiErrorResponse::class))],
    )
    @PostMapping("/wishes")
    fun start(
        @AuthenticationPrincipal authMember: AuthMember,
        @Valid @RequestBody request: WishCreationRequest,
    ): ApiResult<WishCreationResponse> = ApiResult.created(service.start(authMember.id, request.content))
}

data class WishCreationRequest(@field:NotBlank val content: String)
