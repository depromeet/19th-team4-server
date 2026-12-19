package com.moun.app.api.stone.service

import com.moun.app.api.stone.config.StoneAssetProperties
import org.junit.jupiter.api.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DefaultMissionAssetPickerTest {
    private fun picker(count: Int = 107, seed: Int = 7) =
        DefaultMissionAssetPicker(StoneAssetProperties(mission = StoneAssetProperties.Mission(count = count)), Random(seed))

    @Test
    fun `범위 안에서 고르고 최근 번호를 피한다`() {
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
    fun `최근 번호가 범위를 모두 덮으면 전체에서 고르고 범위 밖 번호는 영향이 없다`() {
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
}
