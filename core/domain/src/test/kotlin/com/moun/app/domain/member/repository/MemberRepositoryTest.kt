package com.moun.app.domain.member.repository

import com.moun.app.domain.member.entity.Member
import com.moun.app.support.testsupport.db.MySqlTestContainer
import jakarta.persistence.EntityManager
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportTestcontainers(MySqlTestContainer::class)
class MemberRepositoryTest {
    @Autowired
    lateinit var memberRepository: MemberRepository

    @Autowired
    lateinit var entityManager: EntityManager

    @Autowired
    lateinit var jdbc: JdbcTemplate

    @Test
    @Sql("/withdrawal.sql")
    fun `회원 삭제는 본인의 기록만 지우고 미귀속 분석과 공용 데이터를 남긴다`() {
        val assetCount = jdbc.queryForObject("SELECT COUNT(*) FROM stone_asset", Int::class.java)
        memberRepository.deleteById(1L)
        memberRepository.flush()

        for (table in listOf("member", "wish", "stone", "daily_mission", "mission_record", "daily_fortune")) {
            assertEquals(listOf(2L), jdbc.queryForList("SELECT id FROM $table", Long::class.java), table)
        }
        assertEquals(listOf(2L), jdbc.queryForList("SELECT member_id FROM saju_profile", Long::class.java))
        assertEquals(listOf(2L, 3L), jdbc.queryForList("SELECT id FROM saju_analysis ORDER BY id", Long::class.java))
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM mission", Int::class.java))
        assertEquals(assetCount, jdbc.queryForObject("SELECT COUNT(*) FROM stone_asset", Int::class.java))
    }

    @Test
    fun `저장하면 생성 시각과 수정 시각이 채워진다`() {
        val member = memberRepository.save(Member())
        entityManager.flush()
        entityManager.clear()

        val found = memberRepository.findById(member.id).orElseThrow()

        assertFalse(found.updatedAt.isBefore(found.createdAt))
    }
}
