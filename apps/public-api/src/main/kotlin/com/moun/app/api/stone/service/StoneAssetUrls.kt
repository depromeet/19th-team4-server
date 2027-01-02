package com.moun.app.api.stone.service

import com.moun.app.api.stone.config.StoneAssetProperties
import com.moun.app.domain.stone.entity.Stone
import com.moun.app.domain.stone.entity.StoneType
import org.springframework.stereotype.Component

/**
 * 돌의 에셋 번호를 이미지 URL로 바꾼다. 이미지 목록의 경로 앞에 CloudFront 주소를 붙인다.
 * URL은 저장하지 않고 응답할 때 만든다. 그래서 목록의 경로나 주소를 바꾸면 이미 만든 돌도 다음 응답부터 새 URL을 받는다.
 */
@Component
class StoneAssetUrls(
    private val properties: StoneAssetProperties,
    private val catalog: StoneAssetCatalog,
) {
    fun of(stone: Stone): String? = stone.image?.let { of(it.type, it.number) }

    fun of(type: StoneType, assetNo: Int?): String? {
        if (assetNo == null || properties.baseUrl.isEmpty()) return null
        return catalog.imagePath(type, assetNo)?.let { "${properties.baseUrl}/$it" }
    }
}
