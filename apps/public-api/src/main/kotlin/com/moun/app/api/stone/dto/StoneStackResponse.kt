package com.moun.app.api.stone.dto

import com.fasterxml.jackson.annotation.JsonUnwrapped
import io.swagger.v3.oas.annotations.media.Schema

data class StoneStackResponse(
    @get:JsonUnwrapped
    val stone: StoneResponse,
    @field:Schema(description = "요청 처리 시점의 돌탑 전체 높이(mm). 주춧돌 포함", example = "214")
    val towerHeightMm: Long,
    @field:Schema(description = "이번 쌓기로 처음 달성한 높이(mm). 미달 또는 재요청은 null", example = "200", nullable = true)
    val achievedMilestoneMm: Int?,
)
