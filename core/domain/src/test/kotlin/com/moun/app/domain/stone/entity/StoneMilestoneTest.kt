package com.moun.app.domain.stone.entity

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StoneMilestoneTest {
    @Test
    fun `실제 합이 여섯 기준에 닿거나 넘어서는 순간에만 달성한다`() {
        for (mm in listOf(200, 500, 1000, 1800, 3000, 5000)) {
            val height = mm.toLong()
            assertNull(StoneMilestone.crossedThreshold(height - 26, height - 1))
            assertEquals(mm, StoneMilestone.crossedThreshold(height - 25, height))
            assertEquals(mm, StoneMilestone.crossedThreshold(height - 14, height + 14))
            assertNull(StoneMilestone.crossedThreshold(height, height + 30))
            assertNull(StoneMilestone.crossedThreshold(height + 1, height + 26))
        }
    }
}
