package com.moun.app.api.stone.config

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * 돌 이미지 에셋 설정. 미션돌과 주춧돌은 이미지 묶음과 번호가 따로다.
 *
 * 버전과 이미지 수는 버킷에 올린 이미지와 함께 바뀌므로 환경 변수가 아니라 코드에 두고 리뷰를 거쳐 바꾼다.
 * 이미지를 먼저 올리고 확인한 뒤에 값을 바꿔야 응답에 없는 이미지의 URL이 나가지 않는다.
 *
 * @property baseUrl CloudFront 주소. 비어 있으면(로컬, 테스트) 응답의 `assetUrl`이 null이다
 */
@ConfigurationProperties("stone.asset")
class StoneAssetProperties(
    val mission: Mission = Mission(),
    val foundation: Foundation = Foundation(),
    baseUrl: String = "",
) {
    val baseUrl: String = baseUrl.trim().trimEnd('/')

    init {
        require(this.baseUrl.isEmpty() || this.baseUrl.startsWith("https://")) {
            "stone.asset.base-url은 비어 있거나 https://로 시작해야 합니다"
        }
    }

    /**
     * @property version 미션돌 이미지 묶음의 버전. URL의 `v{version}`이다. 이미지를 바꿀 때는 새 버전 경로에 올리고 이 값을 올린다
     * @property count 미션돌 이미지 수. 번호는 1..count에서 고른다
     * @property recent 새 미션돌이 피할 번호의 수. 같은 소원에서 최근에 받은 미션돌 이만큼과 겹치지 않는다. 0이면 피하지 않는다
     */
    class Mission(val version: Int = 1, val count: Int = 107, val recent: Int = 10) {
        init {
            require(version >= 1) { "stone.asset.mission.version은 1 이상이어야 합니다" }
            require(count >= 1) { "stone.asset.mission.count는 1 이상이어야 합니다" }
            require(recent >= 0) { "stone.asset.mission.recent는 0 이상이어야 합니다" }
        }
    }

    /**
     * @property version 주춧돌 이미지 묶음의 버전
     * @property perStem 일간 하나의 주춧돌 이미지 수. 번호가 일간 순서로 이어지므로 바꾸면 새 버전 경로에 번호를 다시 매겨 올린다
     */
    class Foundation(val version: Int = 1, val perStem: Int = 10) {
        init {
            require(version >= 1) { "stone.asset.foundation.version은 1 이상이어야 합니다" }
            require(perStem >= 1) { "stone.asset.foundation.per-stem은 1 이상이어야 합니다" }
        }
    }
}
