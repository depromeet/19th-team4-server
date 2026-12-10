package com.moun.app.domain.auth.repository

import com.moun.app.domain.auth.entity.SocialAccount
import com.moun.app.domain.member.entity.Member
import com.moun.app.domain.member.repository.MemberRepository
import com.moun.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.dao.DataIntegrityViolationException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportTestcontainers(MySqlTestContainer::class)
class SocialAccountRepositoryTest {
    @Autowired
    lateinit var memberRepository: MemberRepository

    @Autowired
    lateinit var socialAccountRepository: SocialAccountRepository

    @Test
    fun `벤더와 벤더 식별자로 소셜 계정을 찾는다`() {
        val member = memberRepository.save(Member())
        socialAccountRepository.save(SocialAccount(member.id, "KAKAO", "1234567890"))

        val found = socialAccountRepository.findByProviderAndProviderUserId("KAKAO", "1234567890")

        assertEquals(member.id, found?.memberId)
        assertNull(socialAccountRepository.findByProviderAndProviderUserId("NAVER", "1234567890"))
    }

    @Test
    fun `같은 벤더와 벤더 식별자는 두 번 저장할 수 없다`() {
        val member = memberRepository.save(Member())
        socialAccountRepository.saveAndFlush(SocialAccount(member.id, "KAKAO", "1234567890"))

        assertFailsWith<DataIntegrityViolationException> {
            socialAccountRepository.saveAndFlush(SocialAccount(member.id, "KAKAO", "1234567890"))
        }
    }

    @Test
    fun `벤더 식별자는 대소문자를 구분한다`() {
        val member = memberRepository.save(Member())
        socialAccountRepository.saveAndFlush(SocialAccount(member.id, "NAVER", "abcDEF"))
        socialAccountRepository.saveAndFlush(SocialAccount(member.id, "NAVER", "ABCdef"))

        val found = socialAccountRepository.findByProviderAndProviderUserId("NAVER", "abcDEF")

        assertEquals("abcDEF", found?.providerUserId)
    }

    @Test
    fun `없는 회원으로는 소셜 계정을 저장할 수 없다`() {
        assertFailsWith<DataIntegrityViolationException> {
            socialAccountRepository.saveAndFlush(SocialAccount(Long.MAX_VALUE, "KAKAO", "1234567890"))
        }
    }
}
