package com.moun.app.api.stone.service

import com.moun.app.domain.stone.entity.StoneAsset
import com.moun.app.domain.stone.entity.StoneType
import com.moun.app.domain.stone.repository.StoneAssetRepository
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Component

/**
 * 돌 이미지 목록(`stone_asset`)을 처음 쓸 때 한 번 읽어 두고 쓴다.
 * 목록은 마이그레이션으로만 바뀌고 마이그레이션은 배포 때 앱이 뜨면서 실행되므로, 앱이 떠 있는 동안 다시 읽지 않는다.
 */
@Component
class StoneAssetCatalog internal constructor(private val load: () -> List<StoneAsset>) {
    @Autowired
    constructor(repository: StoneAssetRepository) : this(repository::findAll)

    private val assets: List<StoneAsset> by lazy { load().sortedBy { it.assetNo } }

    private val imagePaths: Map<Pair<StoneType, Int>, String> by lazy {
        assets.associate { (it.type to it.assetNo) to it.imagePath }
    }

    private val pickableMissionNos: List<Int> by lazy {
        assets.filter { it.type == StoneType.MISSION && it.isPickable }.map { it.assetNo }
    }

    private val pickableFoundationNos: Map<String, List<Int>> by lazy {
        assets.filter { it.type == StoneType.FOUNDATION && it.isPickable }
            .groupBy({ checkNotNull(it.dayStem) }, { it.assetNo })
    }

    /** 고를 수 없게 한 이미지도 경로를 돌려준다. 이미 그 번호를 받은 돌은 계속 같은 이미지를 보여 줘야 한다 */
    fun imagePath(type: StoneType, assetNo: Int): String? = imagePaths[type to assetNo]

    /** 새 미션돌에 고를 수 있는 번호 */
    fun pickableMissionNos(): List<Int> = pickableMissionNos

    /** 새 주춧돌에 고를 수 있는 그 일간의 번호. 모르는 일간이면 비어 있다 */
    fun pickableFoundationNos(dayStem: String): List<Int> = pickableFoundationNos[dayStem].orEmpty()
}
