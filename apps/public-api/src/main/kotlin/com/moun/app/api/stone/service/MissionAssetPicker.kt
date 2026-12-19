package com.moun.app.api.stone.service

import com.moun.app.api.stone.config.StoneAssetProperties
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Component
import kotlin.random.Random

/** 새 미션돌의 이미지 에셋 번호를 정한다 */
fun interface MissionAssetPicker {
    /** @param recent 같은 소원에서 최근에 받은 미션돌의 번호 */
    fun pick(recent: Collection<Int>): Int
}

/**
 * 최근 미션돌의 번호를 뺀 나머지에서 무작위로 고른다. 돌탑에서 가까이 쌓이는 돌끼리 이미지가 겹치지 않게 하려는 것이고,
 * 오래된 돌과는 겹쳐도 된다. 뺄 번호가 범위를 모두 덮으면 전체에서 고른다. 회원과 사주는 쓰지 않는다.
 */
@Component
class DefaultMissionAssetPicker internal constructor(
    private val properties: StoneAssetProperties,
    private val random: Random,
) : MissionAssetPicker {
    // 보안에 쓰는 값이 아니라 SecureRandom이 필요 없다
    @Autowired
    constructor(properties: StoneAssetProperties) : this(properties, Random.Default)

    override fun pick(recent: Collection<Int>): Int {
        val range = 1..properties.mission.count
        val excluded = recent.toSet()
        return range.filterNot { it in excluded }.ifEmpty { range.toList() }.random(random)
    }
}
