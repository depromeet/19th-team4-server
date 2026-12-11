package com.moun.app.domain.member.repository

import com.moun.app.domain.member.entity.Member
import com.moun.app.support.testsupport.db.MySqlTestContainer
import jakarta.persistence.EntityManager
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import kotlin.test.assertFalse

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
}
