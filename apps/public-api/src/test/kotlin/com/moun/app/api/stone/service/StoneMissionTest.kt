package com.moun.app.api.stone.service

import com.moun.app.domain.member.entity.Member
import com.moun.app.domain.member.repository.MemberRepository
import com.moun.app.domain.mission.event.DailyMissionCompleted
import com.moun.app.domain.stone.entity.StoneStatus
import com.moun.app.domain.stone.entity.StoneType
import com.moun.app.domain.stone.error.StoneErrorCode
import com.moun.app.domain.stone.repository.StoneRepository
import com.moun.app.support.error.DomainException
import com.moun.app.support.testsupport.db.MySqlTestContainer
import jakarta.persistence.EntityManager
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.context.ApplicationEventPublisher
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionTemplate
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

@SpringBootTest
@ImportTestcontainers(MySqlTestContainer::class)
class StoneMissionTest {
    @Autowired
    lateinit var members: MemberRepository

    @Autowired
    lateinit var publisher: ApplicationEventPublisher

    @Autowired
    lateinit var stones: StoneRepository

    @Autowired
    lateinit var service: StoneMissionService

    @Autowired
    lateinit var entityManager: EntityManager

    @Autowired
    lateinit var transactionManager: PlatformTransactionManager

    @Test
    @Transactional
    fun `실천 완료 이벤트를 재발행해도 받은 미션돌이 하나만 남는다`() {
        val event = mission(members.save(Member()).id)
        publisher.publishEvent(event)
        val original = service.getByDailyMissionId(event.dailyMissionId, event.memberId)
        publisher.publishEvent(event.copy(element = "FIRE"))
        entityManager.flush()
        entityManager.clear()

        val restored = service.getByDailyMissionId(event.dailyMissionId, event.memberId)
        assertEquals(original, restored)
        assertEquals(StoneType.MISSION, restored.type)
        assertEquals(StoneStatus.RECEIVED, restored.status)
        assertEquals(event.wishId, restored.wishId)
        assertEquals(event.dailyMissionId, restored.dailyMissionId)
        assertEquals(event.date, restored.stoneDate)
        assertEquals(event.element, restored.element)
        assertTrue(restored.assetNo in 1..107)
        assertNull(restored.stackOrder)
        assertNull(stones.findById(restored.id).orElseThrow().stackedAt)
        val other = members.save(Member())
        val error = assertFailsWith<DomainException> { service.getByDailyMissionId(event.dailyMissionId, other.id) }
        assertEquals(StoneErrorCode.STONE_NOT_FOUND, error.errorCode)
    }

    @Test
    fun `같은 개운법에 두 번째 돌을 저장하면 발행 트랜잭션이 롤백된다`() {
        var memberId = 0L
        assertFailsWith<DataIntegrityViolationException> {
            TransactionTemplate(transactionManager).executeWithoutResult {
                memberId = members.save(Member()).id
                publisher.publishEvent(mission(memberId))
                publisher.publishEvent(mission(members.save(Member()).id))
            }
        }

        val error = assertFailsWith<DomainException> { service.getByDailyMissionId(101L, memberId) }
        assertEquals(StoneErrorCode.STONE_NOT_FOUND, error.errorCode)
    }

    private fun mission(memberId: Long) = DailyMissionCompleted(101L, 1L, memberId, "WOOD", LocalDate.of(2026, 12, 11))
}
