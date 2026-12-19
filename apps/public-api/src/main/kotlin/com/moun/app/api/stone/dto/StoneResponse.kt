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
            assetNo = stone.assetNo,
            assetUrl = assetUrls.of(stone.assetNo),
            stoneDate = stone.stoneDate,
            dailyMissionId = stone.dailyMissionId,
        )
    }
}

internal const val ASSET_NO_DESCRIPTION =
    "미션돌 이미지 에셋 번호(1부터). 주춧돌은 프론트가 사주로 이미지를 정하므로 null이다"
internal const val ASSET_URL_DESCRIPTION =
    "미션돌 이미지 URL. 주춧돌이거나 이미지 주소 설정이 없는 로컬과 테스트에서는 null이다"
