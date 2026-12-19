package com.moun.app.api.stone.service

import com.moun.app.api.stone.config.StoneAssetProperties
import org.springframework.stereotype.Component

/**
 * 미션돌의 에셋 번호를 이미지 URL로 바꾼다. URL은 저장하지 않고 응답할 때 만든다.
 * 그래서 버전이나 주소를 바꾸면 이미 만든 돌도 다음 응답부터 새 URL을 받는다.
 */
@Component
class StoneAssetUrls(private val properties: StoneAssetProperties) {
    fun of(assetNo: Int?): String? {
        if (assetNo == null || properties.baseUrl.isEmpty()) return null
        return "${properties.baseUrl}/stones/v${properties.version}/$assetNo.png"
    }
}
