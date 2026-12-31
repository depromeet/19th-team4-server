package com.moun.app.support.testsupport.arch

import com.tngtech.archunit.core.importer.ClassFileImporter
import org.junit.jupiter.api.Test
import kotlin.test.assertContains
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class ContextRulesTest {
    private val classes = ClassFileImporter().importPackages("com.moun.app.fixturecontext")

    @Test
    fun `허용 목록을 지키면 통과한다`() {
        ContextRules.check(classes, mapOf("member" to setOf("wish"), "wish" to setOf("member")))
    }

    @Test
    fun `C1 허용되지 않은 컨텍스트에 의존하면 실패한다`() {
        val allowed = mapOf("member" to setOf(), "wish" to setOf("member"))

        val error = assertFailsWith<AssertionError> { ContextRules.check(classes, allowed) }

        assertContains(error.message.orEmpty(), "MemberWishReader")
    }

    @Test
    fun `C1 여러 컨텍스트가 위반하면 모든 위반을 한 번에 보고한다`() {
        val allowed = mapOf("member" to setOf<String>(), "wish" to setOf())

        val error = assertFailsWith<AssertionError> { ContextRules.check(classes, allowed) }
        val message = error.message.orEmpty()

        assertContains(message, "MemberWishReader")
        assertContains(message, "WishOwnerReader")
    }

    @Test
    fun `C1 따로 적은 하위 패키지에는 상위 컨텍스트의 허용 목록을 적용하지 않는다`() {
        val allowed = mapOf(
            "member" to setOf(),
            "member.withdrawal" to setOf("member", "wish"),
            "wish" to setOf("member", "member.withdrawal"),
        )

        val error = assertFailsWith<AssertionError> { ContextRules.check(classes, allowed) }

        assertContains(error.message.orEmpty(), "MemberWishReader")
        assertFalse("WithdrawalWishEraser" in error.message.orEmpty())
    }

    @Test
    fun `C1 따로 적은 하위 패키지가 자기 허용 목록에 없는 컨텍스트에 의존하면 실패한다`() {
        val allowed = mapOf(
            "member" to setOf("wish"),
            "member.withdrawal" to setOf("member"),
            "wish" to setOf("member", "member.withdrawal"),
        )

        val error = assertFailsWith<AssertionError> { ContextRules.check(classes, allowed) }

        assertContains(error.message.orEmpty(), "WithdrawalWishEraser")
        assertFalse("MemberWishReader" in error.message.orEmpty())
    }

    @Test
    fun `C1 상위 컨텍스트만 허용됐는데 따로 적은 하위 패키지에 의존하면 실패한다`() {
        val allowed = mapOf(
            "member" to setOf("wish"),
            "member.withdrawal" to setOf("member", "wish"),
            "wish" to setOf("member"),
        )

        val error = assertFailsWith<AssertionError> { ContextRules.check(classes, allowed) }

        assertContains(error.message.orEmpty(), "WishWithdrawalReader")
        assertFalse("WishOwnerReader" in error.message.orEmpty())
    }

    @Test
    fun `허용 목록이 비어 있으면 검사하지 않는다`() {
        ContextRules.check(classes, mapOf())
    }

    @Test
    fun `순환 없는 허용 목록은 통과한다`() {
        ContextRules.checkAllowedList(
            mapOf(
                "member" to setOf(),
                "wish" to setOf("member"),
                "mission" to setOf("member", "wish"),
            ),
        )
    }

    @Test
    fun `C2 허용 목록에 순환이 있으면 실패한다`() {
        val allowed = mapOf(
            "member" to setOf("mission"),
            "wish" to setOf("member"),
            "mission" to setOf("wish"),
        )

        val error = assertFailsWith<AssertionError> { ContextRules.checkAllowedList(allowed) }

        assertContains(error.message.orEmpty(), "member -> mission -> wish -> member")
    }

    @Test
    fun `목록에 없는 컨텍스트를 의존 대상으로 적으면 실패한다`() {
        val error = assertFailsWith<AssertionError> {
            ContextRules.checkAllowedList(mapOf("member" to setOf(), "wish" to setOf("membr")))
        }

        assertContains(error.message.orEmpty(), "membr")
    }

    @Test
    fun `자기 자신을 의존 대상으로 적으면 실패한다`() {
        assertFailsWith<AssertionError> {
            ContextRules.checkAllowedList(mapOf("member" to setOf("member")))
        }
    }
}
