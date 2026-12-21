package com.moun.app.api.wish.service

import com.moun.app.api.saju.profile.service.SajuProfileReader
import com.moun.app.api.saju.profile.service.SajuProfileView
import com.moun.app.api.wish.config.WishProperties
import com.moun.app.domain.ReferenceTables
import com.moun.app.domain.common.time.BusinessDay
import com.moun.app.domain.member.entity.Member
import com.moun.app.domain.member.repository.MemberRepository
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import com.moun.app.domain.saju.calculation.ganji.HeavenlyStem
import com.moun.app.domain.saju.error.SajuErrorCode
import com.moun.app.domain.wish.entity.Wish
import com.moun.app.domain.wish.error.WishErrorCode
import com.moun.app.domain.wish.event.WishStarted
import com.moun.app.domain.wish.repository.WishRepository
import com.moun.app.support.error.CommonErrorCode
import com.moun.app.support.error.DomainException
import com.moun.app.support.testsupport.db.DatabaseCleaner
import com.moun.app.support.testsupport.db.MySqlTestContainer
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.annotation.Bean
import org.springframework.context.event.EventListener
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.PlatformTransactionManager
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.sql.DataSource
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

@SpringBootTest
@ImportTestcontainers(MySqlTestContainer::class)
class WishServiceTest {
    @Autowired private lateinit var repository: WishRepository
    @Autowired private lateinit var members: MemberRepository
    @Autowired private lateinit var publisher: ApplicationEventPublisher
    @Autowired private lateinit var transactionManager: PlatformTransactionManager
    @Autowired private lateinit var listener: WishListener
    @Autowired private lateinit var dataSource: DataSource

    private val clock = Clock.fixed(Instant.parse("2026-12-11T15:00:00Z"), ZoneOffset.UTC)

    @AfterEach
    fun clean() {
        DatabaseCleaner(dataSource, ReferenceTables.NAMES).clean()
        listener.events.clear()
        listener.failure = null
    }

    @Test
    fun `소원을 정규화하고 서울 날짜로 생성하며 같은 내용은 다시 발행하지 않는다`() {
        val member = members.save(Member())
        val other = members.save(Member())
        val profiles = reader()
        val service = service(profiles = profiles)

        val wish = service.start(member.id, "  건강하기  ")

        assertEquals(WishView(wish.id, member.id, "건강하기", LocalDate.of(2026, 12, 12), "WOOD"), wish)
        every { profiles.requireByMemberId(member.id) } throws DomainException(SajuErrorCode.SAJU_PROFILE_NOT_FOUND)
        assertEquals(wish, service.start(member.id, "건강하기"))
        assertEquals(CommonErrorCode.INVALID_INPUT, assertThrows<DomainException> {
            service.start(member.id, "가".repeat(19))
        }.errorCode)
        assertEquals(wish, service.findActive(member.id))
        assertNull(service.findActive(other.id))
        assertEquals(listOf(WishStarted(wish.id, member.id, "WOOD", wish.startedOn, "IM")), listener.events)
        assertEquals(WishErrorCode.WISH_ALREADY_EXISTS, assertThrows<DomainException> {
            service.start(member.id, "일찍 자기")
        }.errorCode)
    }

    @Test
    fun `공백만 있거나 설정 길이를 넘으면 저장하지 않는다`() {
        val memberId = members.save(Member()).id
        val limited = service(properties = WishProperties(contentMaxLength = 2))
        for (content in listOf(" \t ", "가 나")) {
            assertEquals(CommonErrorCode.INVALID_INPUT, assertThrows<DomainException> {
                limited.start(memberId, content)
            }.errorCode)
        }
        assertNull(limited.findActive(memberId))
        assertEquals(emptyList(), listener.events)
        assertEquals("가🌱", limited.start(memberId, " 가🌱 ").content)
    }

    @Test
    fun `기존 길이로 저장한 소원은 제한이 줄어도 같은 요청으로 조회한다`() {
        val memberId = members.save(Member()).id
        val content = "가".repeat(19)
        val existing = service(properties = WishProperties(contentMaxLength = 20)).start(memberId, content)

        assertEquals(existing, service().start(memberId, content))
        assertEquals(1, listener.events.size)
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `동시 최초 요청은 하나만 저장하고 커밋된 소원과 내용을 대조한다`(sameContent: Boolean) {
        val memberId = members.save(Member()).id
        val barrier = CyclicBarrier(2)
        val lookups = AtomicInteger()
        val racingRepository = object : WishRepository by repository {
            override fun findByActiveMemberId(memberId: Long): Wish? {
                val found = repository.findByActiveMemberId(memberId)
                if (lookups.incrementAndGet() <= 2) {
                    assertNull(found)
                    barrier.await(10, TimeUnit.SECONDS)
                }
                return found
            }
        }
        val service = service(racingRepository)
        val contents = listOf("건강하기", if (sameContent) " 건강하기 " else "일찍 자기")

        val results = Executors.newFixedThreadPool(2).use { executor ->
            contents.map { content ->
                executor.submit<Result<WishView>> { runCatching { service.start(memberId, content) } }
            }.map { it.get(20, TimeUnit.SECONDS) }
        }

        val active = requireNotNull(service.findActive(memberId))
        assertEquals(1L, repository.count())
        assertEquals(listOf(active.id), listener.events.map { it.wishId })
        if (sameContent) {
            assertEquals(listOf(active, active), results.map { it.getOrThrow() })
        } else {
            assertEquals(listOf(active), results.mapNotNull { it.getOrNull() })
            val failure = results.single { it.isFailure }.exceptionOrNull() as DomainException
            assertEquals(WishErrorCode.WISH_ALREADY_EXISTS, failure.errorCode)
        }
    }

    @Test
    fun `동기 리스너의 무결성 실패는 소원을 롤백하고 원래 예외를 전달한다`() {
        val memberId = members.save(Member()).id
        val service = service()
        val failure = DataIntegrityViolationException("foundation insert failed")
        listener.failure = failure

        assertSame(failure, assertThrows<DataIntegrityViolationException> {
            service.start(memberId, "건강하기")
        })
        assertNull(service.findActive(memberId))

        listener.failure = null
        val retry = service.start(memberId, "건강하기")
        assertEquals(retry, service.findActive(memberId))
        assertEquals(2, listener.events.size)
    }

    private fun service(
        wishRepository: WishRepository = repository,
        properties: WishProperties = WishProperties(),
        profiles: SajuProfileReader = reader(),
    ): WishService = WishService(wishRepository, properties, BusinessDay(clock), publisher, profiles, transactionManager)

    private fun reader(): SajuProfileReader {
        val profile = mockk<SajuProfileView>()
        every { profile.foundationElement } returns FiveElement.WOOD
        every { profile.calculation.pillars.day.stem } returns HeavenlyStem.IM
        return mockk<SajuProfileReader>().also {
            every { it.requireByMemberId(any()) } returns profile
        }
    }

    @TestConfiguration
    class ListenerConfiguration {
        @Bean
        fun wishListener(jdbc: JdbcTemplate): WishListener = WishListener(jdbc)
    }

    class WishListener(private val jdbc: JdbcTemplate) {
        val events = CopyOnWriteArrayList<WishStarted>()
        var failure: DataIntegrityViolationException? = null

        @EventListener
        fun onWishStarted(event: WishStarted) {
            assertEquals(event.wishId, jdbc.queryForObject(
                "SELECT id FROM wish WHERE active_member_id = ?", Long::class.java, event.memberId,
            ))
            events.add(event)
            failure?.let { throw it }
        }
    }
}
