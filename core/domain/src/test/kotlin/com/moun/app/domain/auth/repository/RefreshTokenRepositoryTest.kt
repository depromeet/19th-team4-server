package com.moun.app.domain.auth.repository

import com.moun.app.domain.auth.entity.RefreshToken
import com.moun.app.domain.member.entity.Member
import com.moun.app.domain.member.repository.MemberRepository
import com.moun.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertNull

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportTestcontainers(MySqlTestContainer::class)
class RefreshTokenRepositoryTest {
    @Autowired
    lateinit var memberRepository: MemberRepository

    @Autowired
    lateinit var refreshTokenRepository: RefreshTokenRepository

    @Test
    fun `해시로 찾는다`() {
        val token = save(CURRENT_HASH)

        assertEquals(token.id, refreshTokenRepository.findByTokenHash(CURRENT_HASH)?.id)
        assertNull(refreshTokenRepository.findByTokenHash(NEW_HASH))
    }

    @Test
    fun `저장된 해시가 같으면 새 해시와 만료 시각으로 교체한다`() {
        val token = save(CURRENT_HASH)

        val updated = refreshTokenRepository.rotate(CURRENT_HASH, NEW_HASH, NEW_EXPIRES_AT, ROTATED_AT)

        assertEquals(1, updated)
        val rotated = refreshTokenRepository.findById(token.id).orElseThrow()
        assertEquals(NEW_HASH, rotated.tokenHash)
        assertEquals(NEW_EXPIRES_AT, rotated.expiresAt)
        assertEquals(ROTATED_AT, rotated.updatedAt)
    }

    @Test
    fun `같은 이전 해시로 두 번 교체하면 두 번째는 0행이다`() {
        save(CURRENT_HASH)
        refreshTokenRepository.rotate(CURRENT_HASH, NEW_HASH, NEW_EXPIRES_AT, ROTATED_AT)

        val updated = refreshTokenRepository.rotate(CURRENT_HASH, OTHER_HASH, NEW_EXPIRES_AT, ROTATED_AT)

        assertEquals(0, updated)
        assertEquals(NEW_HASH, refreshTokenRepository.findByTokenHash(NEW_HASH)?.tokenHash)
    }

    @Test
    fun `해시로 지운 행은 다시 조회되지 않는다`() {
        save(CURRENT_HASH)

        val deleted = refreshTokenRepository.deleteByTokenHash(CURRENT_HASH)

        assertEquals(1, deleted)
        assertNull(refreshTokenRepository.findByTokenHash(CURRENT_HASH))
        assertEquals(0, refreshTokenRepository.deleteByTokenHash(CURRENT_HASH))
    }

    private fun save(tokenHash: String): RefreshToken {
        val member = memberRepository.save(Member())
        return refreshTokenRepository.save(RefreshToken(member.id, tokenHash, EXPIRES_AT))
    }

    companion object {
        private val CURRENT_HASH = "a".repeat(64)
        private val NEW_HASH = "b".repeat(64)
        private val OTHER_HASH = "c".repeat(64)
        private val EXPIRES_AT = LocalDateTime.of(2026, 12, 23, 12, 0)
        private val NEW_EXPIRES_AT = LocalDateTime.of(2026, 12, 30, 12, 0)
        private val ROTATED_AT = LocalDateTime.of(2026, 12, 16, 12, 0)
    }
}
