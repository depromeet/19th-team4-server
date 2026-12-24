package com.moun.app.api.stone.service

import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Component
import kotlin.random.Random

/** 새 주춧돌의 이미지 에셋 번호를 정한다 */
fun interface FoundationAssetPicker {
    /**
     * @param dayStem 회원 사주의 일간(천간 이름, 예: `GAP`)
     * @return 일간을 모르거나 고를 이미지가 없으면 null. 응답의 이미지도 null이 되어 프론트가 기본 이미지를 보여 준다
     */
    fun pick(dayStem: String?): Int?
}

/** 주춧돌 이미지는 일간마다 따로 그렸다. 그 일간의 고를 수 있는 이미지 가운데 무작위로 고른다 */
@Component
class DefaultFoundationAssetPicker internal constructor(
    private val catalog: StoneAssetCatalog,
    private val random: Random,
) : FoundationAssetPicker {
    // 보안에 쓰는 값이 아니라 SecureRandom이 필요 없다
    @Autowired
    constructor(catalog: StoneAssetCatalog) : this(catalog, Random.Default)

    override fun pick(dayStem: String?): Int? =
        dayStem?.let { catalog.pickableFoundationNos(it).randomOrNull(random) }
}
