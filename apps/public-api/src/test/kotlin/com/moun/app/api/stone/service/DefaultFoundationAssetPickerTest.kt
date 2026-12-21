package com.moun.app.api.stone.service

import org.junit.jupiter.api.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DefaultFoundationAssetPickerTest {
    private val assets = listOf("GAP", "EUL", "GYE").flatMapIndexed { index, stem ->
        (1..10).map { foundationAsset(index * 10 + it, stem) }
    }

    private fun picker(seed: Int = 7) = DefaultFoundationAssetPicker(catalogOf(assets), Random(seed))

    @Test
    fun `일간의 이미지 안에서 고르고 그 이미지를 모두 쓴다`() {
        val picker = picker()
        assertEquals((1..10).toSet(), List(500) { picker.pick("GAP") }.toSet())
        assertEquals((11..20).toSet(), List(500) { picker.pick("EUL") }.toSet())
        assertEquals((21..30).toSet(), List(500) { picker.pick("GYE") }.toSet())
    }

    @Test
    fun `일간을 모르거나 그 일간의 이미지가 없으면 번호가 없고 같은 seed면 같은 번호다`() {
        assertNull(picker().pick(null))
        assertNull(picker().pick("UNKNOWN"))
        assertNull(picker().pick("MU"))
        assertEquals(picker(seed = 3).pick("EUL"), picker(seed = 3).pick("EUL"))
    }

    @Test
    fun `고를 수 없게 한 이미지는 고르지 않는다`() {
        val picker = DefaultFoundationAssetPicker(
            catalogOf(listOf(foundationAsset(1, "GAP", pickable = false), foundationAsset(2, "GAP"))),
            Random(1),
        )
        assertEquals(setOf(2), List(50) { picker.pick("GAP") }.toSet())
    }
}
