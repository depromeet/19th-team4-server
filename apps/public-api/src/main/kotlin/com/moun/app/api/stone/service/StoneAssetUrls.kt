package com.moun.app.api.stone.service

import com.moun.app.api.stone.config.StoneAssetProperties
import com.moun.app.domain.stone.entity.Stone
import com.moun.app.domain.stone.entity.StoneType
import org.springframework.stereotype.Component

/**
 * 돌의 에셋 번호를 이미지 URL로 바꾼다. URL은 저장하지 않고 응답할 때 만든다.
 * 그래서 버전이나 주소를 바꾸면 이미 만든 돌도 다음 응답부터 새 URL을 받는다.
 */
@Component
class StoneAssetUrls(private val properties: StoneAssetProperties) {
    fun of(stone: Stone): String? = of(stone.type, stone.assetNo)

    fun of(type: StoneType, assetNo: Int?): String? {
        if (assetNo == null || properties.baseUrl.isEmpty()) return null
        val (kind, version) = when (type) {
            StoneType.FOUNDATION -> "foundation" to properties.foundation.version
            StoneType.MISSION -> "mission" to properties.mission.version
        }
        return "${properties.baseUrl}/stones/$kind/v$version/$assetNo.webp"
    }
}
