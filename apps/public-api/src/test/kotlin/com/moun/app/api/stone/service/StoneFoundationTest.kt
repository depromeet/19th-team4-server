package com.moun.app.api.stone.service

import com.moun.app.domain.member.entity.Member
import com.moun.app.domain.member.repository.MemberRepository
import com.moun.app.domain.stone.entity.StoneStatus
import com.moun.app.domain.stone.entity.StoneType
import com.moun.app.domain.stone.error.StoneErrorCode
import com.moun.app.domain.stone.repository.StoneRepository
import com.moun.app.domain.wish.event.WishStarted
import com.moun.app.support.error.DomainException
import com.moun.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.context.ApplicationEventPublisher
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.transaction.IllegalTransactionStateException
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionTemplate
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@SpringBootTest
@ImportTestcontainers(MySqlTestContainer::class)
class StoneFoundationTest {
    @Autowired
    lateinit var publisher: ApplicationEventPublisher

    @Autowired
    lateinit var members: MemberRepository

    @Autowired
    lateinit var stones: StoneRepository

    @Autowired
    lateinit var stoneService: StoneFoundationService

    @Autowired
    lateinit var transactionManager: PlatformTransactionManager

    @Test
    @Transactional
    fun `이벤트 발행 직후 본인의 주춧돌을 조회할 수 있고 재발행해도 돌이 하나다`() {
        val owner = members.save(Member())
        val other = members.save(Member())
        val event = WishStarted(1L, owner.id, "WOOD", date, "EUL")

        publisher.publishEvent(event)
        val foundation = stoneService.getFoundation(event.wishId, owner.id)
        publisher.publishEvent(WishStarted(event.wishId, owner.id, "FIRE", date.plusDays(1), "GAP"))

        assertEquals(foundation, stoneService.getFoundation(event.wishId, owner.id))
        assertEquals(event.wishId, foundation.wishId)
        assertEquals(StoneType.FOUNDATION, foundation.type)
        assertEquals(StoneStatus.STACKED, foundation.status)
        assertEquals(0, foundation.stackOrder)
        assertEquals("WOOD", foundation.element)
        assertTrue(foundation.assetNo in 11..20)
        assertNull(foundation.assetUrl)
        assertEquals(date, foundation.stoneDate)

        val stone = stones.findById(foundation.id).orElseThrow()
        assertEquals("EUL", stone.dayStem)
        assertEquals(StoneType.FOUNDATION, foundation.assetType)
        assertEquals(0, foundation.horizontalOffsetPercent)
        assertTrue(foundation.heightMm in 25..30)
        assertNull(stone.dailyMissionId)
        assertEquals(stone.grantedAt, stone.stackedAt)
        val error = assertFailsWith<DomainException> { stoneService.getFoundation(event.wishId, other.id) }
        assertEquals(StoneErrorCode.STONE_NOT_FOUND, error.errorCode)
    }

    @Test
    fun `주춧돌의 순서 충돌은 발행 트랜잭션의 쓰기도 롤백한다`() {
        val transaction = TransactionTemplate(transactionManager)
        var publisherWriteId = 0L
        var foundationId = 0L

        assertFailsWith<DataIntegrityViolationException> {
            transaction.executeWithoutResult {
                val first = members.save(Member())
                val second = members.save(Member())
                publisherWriteId = second.id

                publisher.publishEvent(WishStarted(2L, first.id, "WOOD", date, "GAP"))
                foundationId = stoneService.getFoundation(2L, first.id).id
                publisher.publishEvent(WishStarted(2L, second.id, "FIRE", date, "BYEONG"))
            }
        }

        assertFalse(members.existsById(publisherWriteId))
        assertFalse(stones.existsById(foundationId))
    }

    @Test
    fun `트랜잭션 밖에서 주춧돌 이벤트를 발행할 수 없다`() {
        assertFailsWith<IllegalTransactionStateException> {
            publisher.publishEvent(WishStarted(3L, 1L, "WOOD", date, "GAP"))
        }
    }

    private companion object {
        val date = LocalDate.of(2026, 12, 11)
    }
}
