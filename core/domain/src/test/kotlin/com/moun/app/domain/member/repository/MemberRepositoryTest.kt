package com.moun.app.domain.member.repository

import com.moun.app.domain.member.entity.Member
import com.moun.app.support.testsupport.db.MySqlTestContainer
import jakarta.persistence.EntityManager
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportTestcontainers(MySqlTestContainer::class)
class MemberRepositoryTest {
    @Autowired
    lateinit var memberRepository: MemberRepository

    @Autowired
    lateinit var entityManager: EntityManager

    @Test
    fun `저장하면 생성 시각과 수정 시각이 채워진다`() {
        val member = memberRepository.save(Member())
        entityManager.flush()
        entityManager.clear()

        val found = memberRepository.findById(member.id).orElseThrow()

        assertFalse(found.updatedAt.isBefore(found.createdAt))
    }

    @Test
    fun `탈퇴한 회원의 행은 탈퇴 시각과 함께 남고 가입한 회원 조회에서는 빠진다`() {
        val member = memberRepository.save(Member())
        val other = memberRepository.save(Member())
        val withdrawnAt = LocalDateTime.of(2026, 12, 29, 12, 0)

        assertTrue(memberRepository.existsActiveById(member.id))
        assertNotNull(memberRepository.findActiveByIdForUpdate(member.id)).withdraw(withdrawnAt)
        entityManager.flush()
        entityManager.clear()

        assertEquals(withdrawnAt, memberRepository.findById(member.id).orElseThrow().withdrawnAt)
        assertFalse(memberRepository.existsActiveById(member.id))
        assertNull(memberRepository.findActiveByIdForUpdate(member.id))
        assertTrue(memberRepository.existsActiveById(other.id))
    }
}
