package com.moun.app.api

import com.moun.app.api.common.security.AuthMember
import com.moun.app.domain.AppContext
import com.moun.app.support.testsupport.arch.ContextRules
import com.moun.app.support.testsupport.arch.EntityRules
import com.moun.app.support.testsupport.arch.LayerRules
import com.moun.apitest.arch.AuthMemberWithPrincipalController
import com.moun.apitest.arch.AuthMemberWithoutPrincipalController
import com.tngtech.archunit.base.DescribedPredicate.not
import com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage
import com.tngtech.archunit.core.domain.JavaClasses
import com.tngtech.archunit.core.domain.JavaMethod
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.lang.ArchCondition
import com.tngtech.archunit.lang.ArchRule
import com.tngtech.archunit.lang.ConditionEvents
import com.tngtech.archunit.lang.SimpleConditionEvent
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import org.junit.jupiter.api.Test
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.stereotype.Controller
import kotlin.test.assertContains
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

/**
 * 앱 런타임 클래스패스(앱 + core + infra + client + support)를 한 번에 가져와 아키텍처 규칙을 검사한다.
 */
class ArchitectureTest {

    private val classes: JavaClasses = ClassFileImporter()
        .withImportOption(ImportOption.DoNotIncludeTests())
        .importPackages("com.moun.app")

    @Test
    fun `레이어 규칙을 지킨다`() {
        LayerRules.check(classes)
    }

    @Test
    fun `컨텍스트 의존 허용 목록을 지킨다`() {
        val api = resideInAPackage("com.moun.app.api..")

        ContextRules.check(classes.that(not(api)), AppContext.allowed)
        ContextRules.check(classes.that(api), AppContext.apiAllowed)
    }

    @Test
    fun `다른 컨텍스트는 api의 member에 의존하지 않는다`() {
        noClasses().that().resideOutsideOfPackage("com.moun.app.api.member..")
            .should().dependOnClassesThat().resideInAPackage("com.moun.app.api.member..")
            .because("api의 member는 모든 컨텍스트를 의존할 수 있어, 거꾸로 의존하면 순환이 생긴다")
            .check(classes)
    }

    @Test
    fun `엔티티는 다른 컨텍스트 엔티티를 연관관계로 참조하지 않는다`() {
        EntityRules.check(classes, AppContext.allowed.keys)
    }

    @Test
    fun `Controller는 AuthMember를 @AuthenticationPrincipal로 받는다`() {
        authMemberParameterRule.check(classes)
    }

    @Test
    fun `@AuthenticationPrincipal 없이 AuthMember를 받는 Controller를 찾아낸다`() {
        val fixtures = ClassFileImporter().importClasses(
            AuthMemberWithPrincipalController::class.java,
            AuthMemberWithoutPrincipalController::class.java,
        )

        val error = assertFailsWith<AssertionError> { authMemberParameterRule.check(fixtures) }

        assertContains(error.message.orEmpty(), "AuthMemberWithoutPrincipalController")
        assertFalse("AuthMemberWithPrincipalController" in error.message.orEmpty())
    }

    private companion object {
        // @AuthenticationPrincipal이 없으면 Spring MVC가 요청 파라미터로 AuthMember를 만들어 다른 회원으로 행세할 수 있다
        val authMemberParameterRule: ArchRule = methods()
            .that().areDeclaredInClassesThat().areMetaAnnotatedWith(Controller::class.java)
            .should(
                object : ArchCondition<JavaMethod>("AuthMember 파라미터에 @AuthenticationPrincipal을 붙인다") {
                    override fun check(method: JavaMethod, events: ConditionEvents) {
                        method.parameters
                            .filter { it.rawType.isEquivalentTo(AuthMember::class.java) }
                            .filterNot { it.isAnnotatedWith(AuthenticationPrincipal::class.java) }
                            .forEach {
                                events.add(SimpleConditionEvent.violated(method, "${method.fullName}의 AuthMember 파라미터에 @AuthenticationPrincipal이 없다"))
                            }
                    }
                },
            )
            .allowEmptyShould(true)
    }
}
