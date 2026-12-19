package com.moun.app.api.stone.service

import com.moun.app.api.stone.config.StoneAssetProperties
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Component
import kotlin.random.Random

/** 새 주춧돌의 이미지 에셋 번호를 정한다 */
fun interface FoundationAssetPicker {
    /**
     * @param dayStem 회원 사주의 일간(천간 이름, 예: `GAP`)
     * @return 일간을 모르면 null. 응답의 이미지도 null이 되어 프론트가 기본 이미지를 보여 준다
     */
    fun pick(dayStem: String?): Int?
}

/**
 * 일간마다 이미지가 [StoneAssetProperties.Foundation.perStem]장씩 있고, 그 가운데 무작위로 고른다.
 * 번호는 일간 순서대로 이어 붙인다. 갑의 1~10, 을의 11~20, …, 계의 91~100이다.
 */
@Component
class DefaultFoundationAssetPicker internal constructor(
    private val properties: StoneAssetProperties,
    private val random: Random,
) : FoundationAssetPicker {
    // 보안에 쓰는 값이 아니라 SecureRandom이 필요 없다
    @Autowired
    constructor(properties: StoneAssetProperties) : this(properties, Random.Default)

    override fun pick(dayStem: String?): Int? {
        val index = DAY_STEMS.indexOf(dayStem).takeIf { it >= 0 } ?: return null
        val perStem = properties.foundation.perStem
        return index * perStem + random.nextInt(1, perStem + 1)
    }

    companion object {
        /**
         * 천간을 갑부터 계까지 둔다. 번호 묶음의 순서라서 바꾸면 이미 만든 주춧돌의 이미지가 바뀐다.
         * 사주 컨텍스트에 의존하지 않으려고 이름만 둔다.
         */
        val DAY_STEMS: List<String> = listOf("GAP", "EUL", "BYEONG", "JEONG", "MU", "GI", "GYEONG", "SIN", "IM", "GYE")
    }
}
