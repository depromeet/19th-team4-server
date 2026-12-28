package com.moun.app.api.stone.config

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * 돌 이미지 에셋 설정. 이미지 목록(번호와 경로)은 설정이 아니라 `stone_asset` 테이블에 있다.
 *
 * @property baseUrl CloudFront 주소. 이미지 경로 앞에 붙인다. 비어 있으면(로컬, 테스트) 응답의 `assetUrl`이 null이다
 */
@ConfigurationProperties("stone.asset")
class StoneAssetProperties(
    baseUrl: String = "",
) {
    val baseUrl: String = baseUrl.trim().trimEnd('/')

    init {
        require(this.baseUrl.isEmpty() || this.baseUrl.startsWith("https://")) {
            "stone.asset.base-url은 비어 있거나 https://로 시작해야 합니다"
        }
    }
}
