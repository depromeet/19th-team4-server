package com.moun.app.api.stone.service

import com.moun.app.domain.stone.entity.StoneImage
import com.moun.app.domain.stone.entity.StoneType
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Component
import kotlin.random.Random

fun interface MissionAssetPicker {
    fun pick(dayStem: String?, recent: Set<StoneImage>): StoneImage?
}

@Component
class DefaultMissionAssetPicker internal constructor(
    private val catalog: StoneAssetCatalog,
    private val random: Random,
) : MissionAssetPicker {
    @Autowired
    constructor(catalog: StoneAssetCatalog) : this(catalog, Random.Default)

    override fun pick(dayStem: String?, recent: Set<StoneImage>): StoneImage? {
        // 종류를 먼저 뽑으면 천간 이미지 한 장의 확률이 더 높아지므로 전체 후보에서 한 번만 뽑는다.
        val candidates = buildList {
            catalog.pickableMissionNos().forEach { add(StoneImage(StoneType.MISSION, it)) }
            if (dayStem != null) {
                catalog.pickableFoundationNos(dayStem).forEach { add(StoneImage(StoneType.FOUNDATION, it)) }
            }
        }
        return candidates.filterNot { it in recent }.randomOrNull(random)
    }
}
