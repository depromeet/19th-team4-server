package com.moun.app.api.stone.service

import com.moun.app.api.stone.config.StoneAssetProperties
import com.moun.app.domain.saju.calculation.ganji.HeavenlyStem
import org.junit.jupiter.api.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DefaultFoundationAssetPickerTest {
    private fun picker(perStem: Int = 10, seed: Int = 7) =
        DefaultFoundationAssetPicker(StoneAssetProperties(foundation = StoneAssetProperties.Foundation(perStem = perStem)), Random(seed))

    @Test
    fun `일간의 번호 묶음 안에서 고르고 묶음 안의 번호를 모두 쓴다`() {
        val picker = picker()
        assertEquals((1..10).toSet(), List(500) { picker.pick("GAP") }.toSet())
        assertEquals((11..20).toSet(), List(500) { picker.pick("EUL") }.toSet())
        assertEquals((91..100).toSet(), List(500) { picker.pick("GYE") }.toSet())
        val small = picker(perStem = 3)
        assertEquals((10..12).toSet(), List(200) { small.pick("JEONG") }.toSet())
    }

    @Test
    fun `일간을 모르면 번호가 없고 같은 seed면 같은 번호다`() {
        assertNull(picker().pick(null))
        assertNull(picker().pick("UNKNOWN"))
        assertEquals(picker(seed = 3).pick("MU"), picker(seed = 3).pick("MU"))
    }

    @Test
    fun `번호 묶음의 순서는 사주의 천간 순서와 같다`() {
        assertEquals(HeavenlyStem.entries.map { it.name }, DefaultFoundationAssetPicker.DAY_STEMS)
    }
}
