package com.moun.app.support.testsupport.arch

import com.tngtech.archunit.core.domain.JavaClasses
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.lang.ArchRule
import org.junit.jupiter.api.Test
import kotlin.test.assertContains
import kotlin.test.assertFailsWith

class LayerRulesTest {
    private val classes: JavaClasses = ClassFileImporter().importPackages("com.moun.app.fixturelayer")

    private val validClasses: JavaClasses = ClassFileImporter().importClasses(
        com.moun.app.fixturelayer.member.Member::class.java,
        com.moun.app.fixturelayer.member.MemberRepository::class.java,
        com.moun.app.fixturelayer.member.MemberResponse::class.java,
        com.moun.app.fixturelayer.member.MemberService::class.java,
        com.moun.app.fixturelayer.member.MemberController::class.java,
    )

    @Test
    fun `규칙을 지키는 코드는 통과한다`() {
        LayerRules.check(validClasses)
    }

    @Test
    fun `L1 Controller가 Repository에 의존하면 실패한다`() {
        assertViolation(LayerRules.controllerShouldNotDependOnRepository, "RepositoryCallingController")
    }

    @Test
    fun `L2 Controller가 Entity에 의존하면 실패한다`() {
        assertViolation(LayerRules.controllerShouldNotDependOnEntity, "EntityReturningController")
    }

    @Test
    fun `L3 Service가 Controller를 참조하면 실패한다`() {
        assertViolation(LayerRules.serviceShouldNotDependOnController, "ControllerCallingService")
    }

    @Test
    fun `대상 클래스가 없어도 통과한다`() {
        LayerRules.check(ClassFileImporter().importClasses(String::class.java))
    }

    private fun assertViolation(rule: ArchRule, violator: String) {
        val error = assertFailsWith<AssertionError> { rule.check(classes) }
        assertContains(error.message.orEmpty(), violator)
    }
}
