package com.moun.app.api.stone.dto

import com.moun.app.api.stone.service.StoneAssetUrls
import com.moun.app.domain.stone.entity.Stone
import com.moun.app.domain.stone.entity.StoneStatus
import com.moun.app.domain.stone.entity.StoneType
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate

data class StoneResponse(
    val id: Long,
    val wishId: Long,
    val type: StoneType,
    val status: StoneStatus,
    val stackOrder: Int?,
    val element: String,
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
    val stoneDate: LocalDate,
    val dailyMissionId: Long?,
) {
    companion object {
        fun from(stone: Stone, assetUrls: StoneAssetUrls): StoneResponse = StoneResponse(
            id = stone.id,
            wishId = stone.wishId,
            type = stone.type,
            status = stone.status,
            stackOrder = stone.stackOrder,
            element = stone.element,
            heightMm = stone.heightMm,
            horizontalOffsetPercent = stone.horizontalOffsetPercent,
            assetType = stone.image?.type,
            assetNo = stone.image?.number,
            assetUrl = assetUrls.of(stone),
            stoneDate = stone.stoneDate,
            dailyMissionId = stone.dailyMissionId,
        )
    }
}

internal const val HEIGHT_DESCRIPTION = "쌓은 돌 높이(mm, 25~30). 아직 쌓지 않았으면 null"
internal const val OFFSET_DESCRIPTION = "돌 너비 기준 좌우 위치(%). 왼쪽 -8~-1, 오른쪽 1~8, 주춧돌 0. 아직 쌓지 않았으면 null"
internal const val ASSET_TYPE_DESCRIPTION = "이미지 종류. FOUNDATION은 천간, MISSION은 일반 이미지. 돌 역할과 다를 수 있으며 이미지가 없으면 null"
internal const val ASSET_NO_DESCRIPTION = "이미지 종류별 번호. 천간 1~100, 일반 1~107. 이미지가 없으면 null"
internal const val ASSET_URL_DESCRIPTION =
    "돌 이미지(WebP) URL. 번호가 없거나 이미지 주소 설정이 없는 로컬과 테스트에서는 null이다"
