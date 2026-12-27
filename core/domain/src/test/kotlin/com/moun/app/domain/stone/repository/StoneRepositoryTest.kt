package com.moun.app.domain.stone.repository

import com.moun.app.domain.stone.entity.Stone
import com.moun.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.data.domain.Limit
import org.springframework.test.context.jdbc.Sql
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.test.assertEquals

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportTestcontainers(MySqlTestContainer::class)
class StoneRepositoryTest {
    @Autowired
    lateinit var repository: StoneRepository

    @Test
    @Sql(statements = ["INSERT INTO member (id, created_at, updated_at) VALUES (10, NOW(), NOW())"])
    fun `최근 미션돌 번호를 새것부터 개수만큼 읽고 주춧돌과 다른 소원은 뺀다`() {
        repository.save(Stone.foundation(WISH, MEMBER, "WOOD", 3, DAY, NOW))
        listOf(5, 9, 5, 30, 7).forEachIndexed { index, assetNo -> mission(WISH, index + 1L, assetNo) }
        mission(OTHER_WISH, 100L, 77)

        assertEquals(listOf(7, 30, 5), repository.findRecentAssetNosByWishId(WISH, Limit.of(3)))
        assertEquals(listOf(7, 30, 5, 9, 5), repository.findRecentAssetNosByWishId(WISH, Limit.of(10)))
        assertEquals(listOf(77), repository.findRecentAssetNosByWishId(OTHER_WISH, Limit.of(3)))
    }

    private fun mission(wishId: Long, dailyMissionId: Long, assetNo: Int) {
        repository.save(Stone.mission(dailyMissionId, wishId, MEMBER, "FIRE", assetNo, DAY.plusDays(dailyMissionId), NOW))
    }

    private companion object {
        const val WISH = 1L
        const val OTHER_WISH = 2L
        const val MEMBER = 10L
        val DAY: LocalDate = LocalDate.of(2026, 12, 20)
        val NOW: LocalDateTime = LocalDateTime.of(2026, 12, 20, 9, 0)
    }
}
