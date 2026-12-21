package com.moun.app.api.stone.service

import org.junit.jupiter.api.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DefaultMissionAssetPickerTest {
    private fun picker(count: Int = 107, seed: Int = 7, unpickable: Set<Int> = emptySet()) = DefaultMissionAssetPicker(
        catalogOf((1..count).map { missionAsset(it, pickable = it !in unpickable) }),
        Random(seed),
    )

    @Test
    fun `목록 안에서 고르고 최근 번호를 피한다`() {
        val picker = picker()
        assertTrue(picker.pick(emptyList()) in 1..107)
        assertEquals(107, picker.pick((1..106).toList()))

        val recent = (1..10).toList()
        repeat(200) {
            val picked = picker.pick(recent)
            assertTrue(picked in 11..107)
        }
    }

    @Test
    fun `최근 번호가 후보를 모두 덮으면 후보 전체에서 고르고 목록에 없는 번호는 영향이 없다`() {
        assertTrue(picker(count = 3).pick(listOf(1, 2, 3)) in 1..3)
        assertEquals(2, picker(count = 2).pick(listOf(1, 150)))
    }

    @Test
    fun `최근이 아닌 번호는 다시 나올 수 있고 같은 seed면 같은 번호다`() {
        val picker = picker(count = 12)
        val picks = List(300) { picker.pick(listOf(1, 2)) }
        assertFalse(1 in picks || 2 in picks)
        assertEquals((3..12).toSet(), picks.toSet())
        assertEquals(picker(seed = 3).pick(emptyList()), picker(seed = 3).pick(emptyList()))
    }

    @Test
    fun `고를 수 없게 한 이미지는 고르지 않고 고를 이미지가 없으면 null이다`() {
        val picker = picker(count = 5, unpickable = setOf(2, 4))
        assertEquals(setOf(1, 3, 5), List(200) { picker.pick(emptyList()) }.toSet())
        assertNull(picker(count = 2, unpickable = setOf(1, 2)).pick(emptyList()))
        assertNull(DefaultMissionAssetPicker(catalogOf(emptyList()), Random(1)).pick(emptyList()))
    }
}
