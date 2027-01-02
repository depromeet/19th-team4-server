package com.moun.app.api.stone.dto

import com.fasterxml.jackson.annotation.JsonInclude
import com.moun.app.domain.stone.entity.StoneType
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate

@Schema(oneOf = [StoneDetailResponse.Foundation::class, StoneDetailResponse.Mission::class])
sealed interface StoneDetailResponse {
    val date: LocalDate

    data class Foundation(
        override val date: LocalDate,
        val content: String,
        @field:Schema(description = HEIGHT_DESCRIPTION, nullable = true)
        val heightMm: Int?,
        @field:Schema(description = OFFSET_DESCRIPTION, nullable = true)
        val horizontalOffsetPercent: Int?,
        @field:Schema(description = ASSET_TYPE_DESCRIPTION, nullable = true)
        val assetType: StoneType?,
        @field:Schema(description = ASSET_NO_DESCRIPTION, example = "23", nullable = true)
        val assetNo: Int?,
        @field:Schema(description = ASSET_URL_DESCRIPTION, nullable = true)
        val assetUrl: String?,
    ) : StoneDetailResponse

    data class Mission(
        override val date: LocalDate,
        val name: String,
        @field:JsonInclude(JsonInclude.Include.NON_NULL)
        val record: String?,
        @field:Schema(description = HEIGHT_DESCRIPTION, nullable = true)
        val heightMm: Int?,
        @field:Schema(description = OFFSET_DESCRIPTION, nullable = true)
        val horizontalOffsetPercent: Int?,
        @field:Schema(description = ASSET_TYPE_DESCRIPTION, nullable = true)
        val assetType: StoneType?,
        @field:Schema(description = ASSET_NO_DESCRIPTION, example = "47", nullable = true)
        val assetNo: Int?,
        @field:Schema(description = ASSET_URL_DESCRIPTION, nullable = true)
        val assetUrl: String?,
    ) : StoneDetailResponse
}
