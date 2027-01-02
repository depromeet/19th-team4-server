package com.moun.app.domain.stone.entity

import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class StonePlacementTest {
    @Test
    fun `주춧돌은 중앙에 놓이고 미션돌은 최초 배치에서만 높이와 위치가 정해진다`() {
        val now = LocalDateTime.of(2026, 12, 29, 12, 0)
        val random = Random(74)
        val image = StoneImage(StoneType.FOUNDATION, 1)
        val heights = mutableSetOf<Int>()
        val offsets = mutableSetOf<Int>()

        repeat(300) { index ->
            val wish = index + 1L
            val base = Stone.foundation(wish, 1, "FIRE", 2, now.toLocalDate(), now, "GAP", random)
            assertEquals(0, base.horizontalOffsetPercent)
            heights.add(checkNotNull(base.heightMm))

            val stone = Stone.mission(wish, wish, 1, "FIRE", image, now.toLocalDate(), now)
            assertNull(stone.heightMm)
            assertNull(stone.horizontalOffsetPercent)
            stone.stack(1, now, random)
            val height = checkNotNull(stone.heightMm)
            val offset = checkNotNull(stone.horizontalOffsetPercent)
            heights.add(height)
            offsets.add(offset)

            assertFailsWith<IllegalStateException> { stone.stack(2, now.plusDays(1), random) }
            assertEquals(height, stone.heightMm)
            assertEquals(offset, stone.horizontalOffsetPercent)
            assertEquals(image, stone.image)
        }
        assertEquals((25..30).toSet(), heights.toSet())
        assertEquals((-8..8).toSet() - 0, offsets.toSet())
    }
}
