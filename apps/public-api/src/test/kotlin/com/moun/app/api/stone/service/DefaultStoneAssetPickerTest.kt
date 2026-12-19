package com.moun.app.api.stone.service

import com.moun.app.api.stone.config.StoneAssetProperties
import org.junit.jupiter.api.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DefaultStoneAssetPickerTest {
    private fun picker(count: Int = 100, seed: Int = 7) =
        DefaultStoneAssetPicker(StoneAssetProperties(count = count), Random(seed))

    @Test
    fun `범위 안에서 고르고 같은 소원에서 쓴 번호를 피한다`() {
        val picker = picker()
        assertTrue(picker.pick(emptyList()) in 1..100)
        assertEquals(100, picker.pick((1..99).toList()))

        val used = mutableListOf<Int>()
        repeat(100) { used += picker.pick(used) }
        assertEquals((1..100).toList(), used.sorted())
    }

    @Test
    fun `모두 쓴 뒤에는 가장 적게 쓴 번호에서 고른다`() {
        val used = (1..100).toList() + (1..100).filter { it != 42 }
        assertEquals(42, picker().pick(used))
    }

    @Test
    fun `범위 밖의 번호는 무시하고 같은 seed면 같은 번호다`() {
        assertEquals(1, picker(count = 1).pick(listOf(1, 2, 150)))
        assertEquals(2, picker(count = 2).pick(listOf(1, 150, 150)))
        assertEquals(picker(seed = 3).pick(emptyList()), picker(seed = 3).pick(emptyList()))
    }
}
