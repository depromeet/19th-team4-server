package com.moun.app.api.stone.service

import com.moun.app.api.stone.config.StoneAssetProperties
import com.moun.app.domain.stone.entity.StoneType
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StoneAssetUrlsTest {
    private val catalog = catalogOf(
        listOf(missionAsset(47), missionAsset(48, pickable = false), foundationAsset(23, "BYEONG")),
    )

    @Test
    fun `목록의 이미지 경로 앞에 주소를 붙이고 고를 수 없게 한 이미지도 URL을 준다`() {
        val urls = StoneAssetUrls(StoneAssetProperties(baseUrl = "https://assets.example/"), catalog)

        assertEquals("https://assets.example/stones/mission/v1/47.webp", urls.of(StoneType.MISSION, 47))
        assertEquals("https://assets.example/stones/mission/v1/48.webp", urls.of(StoneType.MISSION, 48))
        assertEquals("https://assets.example/stones/foundation/v1/23.webp", urls.of(StoneType.FOUNDATION, 23))
    }

    @Test
    fun `번호가 없거나 목록에 없는 번호이거나 주소가 비어 있으면 null이다`() {
        val urls = StoneAssetUrls(StoneAssetProperties(baseUrl = "https://assets.example"), catalog)

        assertNull(urls.of(StoneType.FOUNDATION, null))
        assertNull(urls.of(StoneType.MISSION, 23))
        assertNull(urls.of(StoneType.FOUNDATION, 47))
        assertNull(StoneAssetUrls(StoneAssetProperties(), catalog).of(StoneType.MISSION, 47))
    }

    @Test
    fun `목록은 처음 쓸 때 한 번만 읽는다`() {
        var loads = 0
        val catalog = StoneAssetCatalog { loads++; listOf(missionAsset(1)) }
        val urls = StoneAssetUrls(StoneAssetProperties(baseUrl = "https://assets.example"), catalog)

        assertEquals(0, loads)
        repeat(3) { urls.of(StoneType.MISSION, 1) }
        catalog.pickableMissionNos()
        assertEquals(1, loads)
    }
}
