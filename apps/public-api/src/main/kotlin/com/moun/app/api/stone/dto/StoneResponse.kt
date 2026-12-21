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
            assetUrl = assetUrls.of(stone),
            stoneDate = stone.stoneDate,
            dailyMissionId = stone.dailyMissionId,
        )
    }
}

internal const val ASSET_NO_DESCRIPTION =
    "이미지 에셋 번호(1부터). 미션돌은 1~107, 주춧돌은 1~100이고 번호는 서로 따로다. " +
        "이미지 번호를 두기 전에 만든 주춧돌, 고를 수 있는 이미지가 없었던 돌은 null이고 프론트는 기본 이미지를 보여 준다"
internal const val ASSET_URL_DESCRIPTION =
    "돌 이미지(WebP) URL. 번호가 없거나 이미지 주소 설정이 없는 로컬과 테스트에서는 null이다"
