package com.moun.app.api.stone.service

import com.moun.app.api.stone.config.StoneAssetProperties
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Component
import kotlin.random.Random

/** 새 미션돌의 이미지 에셋 번호를 정한다 */
fun interface StoneAssetPicker {
    /** @param used 같은 소원의 미션돌이 이미 쓴 번호. 지금 범위 밖의 값은 무시한다 */
    fun pick(used: Collection<Int>): Int
}

/**
 * 같은 소원에서 가장 적게 쓴 번호 가운데 무작위로 고른다. 그래서 이미지를 다 쓰기 전까지 한 돌탑 안에서 겹치지 않는다.
 * 회원과 사주는 쓰지 않는다.
 */
@Component
class DefaultStoneAssetPicker internal constructor(
    private val properties: StoneAssetProperties,
    private val random: Random,
) : StoneAssetPicker {
    // 보안에 쓰는 값이 아니라 SecureRandom이 필요 없다
    @Autowired
    constructor(properties: StoneAssetProperties) : this(properties, Random.Default)

    override fun pick(used: Collection<Int>): Int {
        val range = 1..properties.count
        val counts = used.filter { it in range }.groupingBy { it }.eachCount()
        val least = range.minOf { counts[it] ?: 0 }
        return range.filter { (counts[it] ?: 0) == least }.random(random)
    }
}
