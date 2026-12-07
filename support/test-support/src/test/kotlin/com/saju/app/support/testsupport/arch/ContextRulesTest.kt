package com.saju.app.support.testsupport.arch

import com.tngtech.archunit.core.importer.ClassFileImporter
import org.junit.jupiter.api.Test
import kotlin.test.assertContains
import kotlin.test.assertFailsWith

class ContextRulesTest {
    private val classes = ClassFileImporter().importPackages("com.saju.app.fixturecontext")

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
