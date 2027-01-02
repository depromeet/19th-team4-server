package com.moun.app.api.stone.service

import com.moun.app.domain.stone.entity.StoneImage
import com.moun.app.domain.stone.entity.StoneType
import org.junit.jupiter.api.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DefaultMissionAssetPickerTest {
    private val general = StoneImage(StoneType.MISSION, 1)
    private val stem = StoneImage(StoneType.FOUNDATION, 1)
    private val catalog = catalogOf(
        listOf(
            missionAsset(1), missionAsset(2, pickable = false),
            foundationAsset(1, "GAP"), foundationAsset(2, "GAP", pickable = false), foundationAsset(11, "EUL"),
        ),
    )

    @Test
    fun `같은 번호라도 종류가 다르면 별개이며 다른 일간과 비활성 이미지는 고르지 않는다`() {
        val picker = DefaultMissionAssetPicker(catalog, Random(7))
        assertEquals(stem, picker.pick("GAP", setOf(general)))
        assertEquals(general, picker.pick("GAP", setOf(stem)))
        assertEquals(StoneImage(StoneType.FOUNDATION, 11), picker.pick("EUL", setOf(general)))
        assertEquals(general, picker.pick(null, emptySet()))
        assertNull(picker.pick(null, setOf(general)))
        assertNull(picker.pick("GAP", setOf(general, stem)))
    }

    @Test
    fun `일반 107장과 해당 일간 10장을 하나의 후보군에서 추첨한다`() {
        val assets = (1..107).map { missionAsset(it) } + (1..10).map { foundationAsset(it, "GAP") }
        val picker = DefaultMissionAssetPicker(catalogOf(assets), Random(7))
        val expected = assets.map { StoneImage(it.type, it.assetNo) }
        val random = Random(7)
        repeat(300) {
            assertEquals(expected.random(random), picker.pick("GAP", emptySet()))
        }
    }
}
