package com.moun.app.domain.stone.repository

import com.moun.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator
import kotlin.test.assertEquals
import kotlin.test.assertNull

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportTestcontainers(MySqlTestContainer::class)
class StonePlacementMigrationTest @Autowired constructor(private val jdbc: JdbcTemplate) {
    @Test
    fun `기존 웹과 같은 높이와 위치를 복원하고 미사용 돌과 새로 배치한 돌은 건드리지 않는다`() {
        // 556c9a2의 stoneHeightMm, stoneSway로 계산한 값. ID의 하위 32비트만 사용한다.
        val expected = mapOf(1 to (26 to 0), 2 to (30 to -6), 4 to (27 to 1), 11 to (30 to -8), 18 to (25 to -1))
        val base = -4294967296L // 자동 증가 ID에 영향을 주지 않고 하위 32비트가 같은 값을 사용한다.
        for (key in expected.keys + listOf(21, 22, 23)) {
            val foundation = key == 1 || key == 23
            jdbc.update(
                """
                INSERT INTO stone (id, wish_id, member_id, daily_mission_id, type, element, asset_no,
                    status, stack_order, stone_date, granted_at, created_at, updated_at)
                VALUES (?, ?, 1, ?, ?, 'WOOD', ?, ?, ?, CURRENT_DATE, NOW(), NOW(), NOW())
                """.trimIndent(),
                base + key, if (key == 23) 202 else 101, if (foundation) null else base + key,
                if (foundation) "FOUNDATION" else "MISSION", if (key == 23) null else 14,
                if (key == 21) "RECEIVED" else "STACKED", if (key == 21) null else if (foundation) 0 else key,
            )
        }
        jdbc.update("UPDATE stone SET height_mm = 27, horizontal_offset_percent = 8 WHERE id = ?", base + 22)
        val script = ClassPathResource("db/migration/V202612290111__backfill_stone_placement.sql")
        repeat(2) { ResourceDatabasePopulator(script).execute(checkNotNull(jdbc.dataSource)) }

        fun row(key: Int) = jdbc.queryForMap("SELECT * FROM stone WHERE id = ?", base + key)
        for ((key, placement) in expected + (22 to (27 to 8))) {
            val stone = row(key)
            assertEquals(placement, stone["height_mm"] to stone["horizontal_offset_percent"])
            assertEquals(14, stone["asset_no"])
            assertEquals(if (key == 1) "FOUNDATION" else "MISSION", stone["asset_type"])
        }
        assertEquals("EUL", row(1)["day_stem"])
        assertNull(row(23)["day_stem"])
        assertNull(row(21)["height_mm"])
        assertNull(row(21)["horizontal_offset_percent"])
    }
}
