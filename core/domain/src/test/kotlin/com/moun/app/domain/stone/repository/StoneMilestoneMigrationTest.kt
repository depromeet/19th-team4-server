package com.moun.app.domain.stone.repository

import com.moun.app.domain.stone.entity.StoneMilestone
import com.moun.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator
import java.time.LocalDateTime
import kotlin.test.assertEquals

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportTestcontainers(MySqlTestContainer::class)
class StoneMilestoneMigrationTest @Autowired constructor(
    private val jdbc: JdbcTemplate,
    private val milestones: StoneMilestoneRepository,
) {
    @Test
    fun `코드의 달성 단계는 모두 stone_milestone의 CHECK를 통과한다`() {
        // 코드에만 단계를 더하면 그 단계를 넘는 쌓기가 CHECK 위반으로 롤백된다
        jdbc.update(
            """
            INSERT INTO stone (id, wish_id, member_id, type, element, status, stack_order,
                stone_date, granted_at, stacked_at, height_mm, horizontal_offset_percent, created_at, updated_at)
            VALUES (-1, 1, 1, 'FOUNDATION', 'WOOD', 'STACKED', 0, CURRENT_DATE, NOW(), NOW(), 25, 0, NOW(), NOW())
            """.trimIndent(),
        )
        StoneMilestone.THRESHOLDS_MM.forEach { mm ->
            jdbc.update(
                "INSERT INTO stone_milestone (wish_id, threshold_mm, stone_id, achieved_at) VALUES (1, ?, -1, NOW())",
                mm,
            )
        }

        assertEquals(StoneMilestone.THRESHOLDS_MM, milestones.findAll().map { it.thresholdMm }.sorted())
    }

    @Test
    fun `기존 550mm 탑과 5m 탑에서 소원별로 처음 통과한 돌과 시각만 기록한다`() {
        val start = LocalDateTime.of(2026, 12, 1, 0, 0)
        // 쌓은 순서와 ID 순서를 반대로 둔다. 주춧돌 포함 22개는 550mm, 200개는 5000mm다.
        for ((wish, size) in listOf(1L to 22, 2L to 200)) {
            jdbc.batchUpdate(
                """
                INSERT INTO stone (id, wish_id, member_id, daily_mission_id, type, element, status, stack_order,
                    stone_date, granted_at, stacked_at, height_mm, horizontal_offset_percent, created_at, updated_at)
                VALUES (?, ?, 1, ?, ?, 'WOOD', 'STACKED', ?, CURRENT_DATE, NOW(), ?, 25, ?, NOW(), NOW())
                """.trimIndent(),
                (0 until size).map { order ->
                    val id = -1000 * wish - order
                    arrayOf<Any?>(
                        id, wish, if (order == 0) null else id, if (order == 0) "FOUNDATION" else "MISSION",
                        order, start.plusDays(order.toLong()), if (order == 0) 0 else 2,
                    )
                },
            )
        }
        val script = ClassPathResource("db/migration/V202612290124__backfill_stone_milestones.sql")
        repeat(2) { ResourceDatabasePopulator(script).execute(checkNotNull(jdbc.dataSource)) }

        val byWish = milestones.findAll().groupBy { it.wishId }
        assertEquals(listOf(200, 500), byWish.getValue(1).map { it.thresholdMm }.sorted())
        val large = byWish.getValue(2).sortedBy { it.thresholdMm }
        assertEquals(listOf(200, 500, 1000, 1800, 3000, 5000), large.map { it.thresholdMm })
        byWish.values.flatten().forEach {
            val order = it.thresholdMm / 25 - 1L
            assertEquals(-1000 * it.wishId - order, it.stoneId)
            assertEquals(start.plusDays(order), it.achievedAt)
        }
        jdbc.update("DELETE FROM stone WHERE wish_id = 1")
        assertEquals(6L, milestones.count())
    }
}
