package com.moun.app.api.stone.service

import com.moun.app.domain.stone.entity.StoneAsset
import com.moun.app.domain.stone.entity.StoneType

internal fun catalogOf(assets: List<StoneAsset>) = StoneAssetCatalog { assets }

internal fun missionAsset(no: Int, pickable: Boolean = true) =
    StoneAsset(StoneType.MISSION, no, null, "stones/mission/v1/$no.webp", pickable)

internal fun foundationAsset(no: Int, dayStem: String, pickable: Boolean = true) =
    StoneAsset(StoneType.FOUNDATION, no, dayStem, "stones/foundation/v1/$no.webp", pickable)
