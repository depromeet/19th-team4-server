package com.moun.app.api.stone.config

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * 돌 이미지 에셋 설정. 이미지 목록(번호와 경로)은 설정이 아니라 `stone_asset` 테이블에 있다.
 *
 * @property recent 새 미션돌이 피할 번호의 수. 같은 소원에서 최근에 받은 미션돌 이만큼과 겹치지 않는다. 0이면 피하지 않는다
 * @property baseUrl CloudFront 주소. 이미지 경로 앞에 붙인다. 비어 있으면(로컬, 테스트) 응답의 `assetUrl`이 null이다
 */
@ConfigurationProperties("stone.asset")
class StoneAssetProperties(
    val recent: Int = 10,
    baseUrl: String = "",
) {
    val baseUrl: String = baseUrl.trim().trimEnd('/')

    init {
        require(recent >= 0) { "stone.asset.recent는 0 이상이어야 합니다" }
        require(this.baseUrl.isEmpty() || this.baseUrl.startsWith("https://")) {
            "stone.asset.base-url은 비어 있거나 https://로 시작해야 합니다"
        }
    }
}
