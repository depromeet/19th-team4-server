package com.moun.app.api.stone.service

import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Component
import kotlin.random.Random

/** 새 미션돌의 이미지 에셋 번호를 정한다 */
fun interface MissionAssetPicker {
    /**
     * @param recent 같은 소원에서 최근에 받은 미션돌의 번호
     * @return 고를 이미지가 없으면 null. 응답의 이미지도 null이 되어 프론트가 기본 이미지를 보여 준다
     */
    fun pick(recent: Collection<Int>): Int?
}

/**
 * 고를 수 있는 미션돌 이미지 가운데 최근 미션돌의 번호를 뺀 나머지에서 무작위로 고른다. 돌탑에서 가까이 쌓이는 돌끼리
 * 이미지가 겹치지 않게 하려는 것이고, 오래된 돌과는 겹쳐도 된다. 뺄 번호가 후보를 모두 덮으면 후보 전체에서 고른다.
 * 회원과 사주는 쓰지 않는다.
 */
@Component
class DefaultMissionAssetPicker internal constructor(
    private val catalog: StoneAssetCatalog,
    private val random: Random,
) : MissionAssetPicker {
    // 보안에 쓰는 값이 아니라 SecureRandom이 필요 없다
    @Autowired
    constructor(catalog: StoneAssetCatalog) : this(catalog, Random.Default)

    override fun pick(recent: Collection<Int>): Int? {
        val candidates = catalog.pickableMissionNos()
        val excluded = recent.toSet()
        return candidates.filterNot { it in excluded }.ifEmpty { candidates }.randomOrNull(random)
    }
}
