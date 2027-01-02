package com.moun.app.domain.stone.repository

import com.moun.app.domain.stone.entity.Stone
import com.moun.app.domain.stone.entity.StoneImage
import com.moun.app.domain.stone.entity.StoneStatus
import com.moun.app.domain.stone.entity.StoneType
import com.moun.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.testcontainers.context.ImportTestcontainers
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
    fun `지급 순서와 무관하게 같은 소원에 최근 쌓은 세 돌만 읽는다`() {
        val foundation = repository.save(Stone.foundation(WISH, MEMBER, "WOOD", 3, DAY, NOW))
        val first = mission(WISH, 1L, 5)
        val second = mission(WISH, 2L, 9)
        mission(WISH, 3L, 7)
        mission(OTHER_WISH, 100L, 77).stack(1, NOW)
        fun recent() = repository.findTop3ByWishIdAndStatusOrderByStackOrderDesc(WISH, StoneStatus.STACKED)

        second.stack(1, NOW)
        first.stack(2, NOW)
        assertEquals(listOf(first, second, foundation), recent())
        val third = mission(WISH, 4L, 5)
        third.stack(3, NOW)
        assertEquals(listOf(third, first, second), recent())
    }

    private fun mission(wishId: Long, dailyMissionId: Long, assetNo: Int) = repository.save(
        Stone.mission(dailyMissionId, wishId, MEMBER, "FIRE", StoneImage(StoneType.MISSION, assetNo), DAY, NOW),
    )

    private companion object {
        const val WISH = 1L
        const val OTHER_WISH = 2L
        const val MEMBER = 10L
        val DAY: LocalDate = LocalDate.of(2026, 12, 20)
        val NOW: LocalDateTime = LocalDateTime.of(2026, 12, 20, 9, 0)
    }
}
