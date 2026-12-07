package com.saju.app.support.testsupport.arch

import com.tngtech.archunit.core.domain.JavaClasses
import com.tngtech.archunit.lang.ArchRule
import com.tngtech.archunit.lang.CompositeArchRule
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses

/**
 * Controller, Service, Repository, Entity 사이의 레이어 규칙.
 *
 * 레이어는 패키지 이름이 아니라 어노테이션과 상위 타입으로 판별한다.
 * 타입은 이름으로 참조해서 이 모듈이 Spring Web, Spring Data, JPA에 의존하지 않게 한다.
 */
object LayerRules {
    private const val CONTROLLER = "org.springframework.stereotype.Controller"
    private const val SERVICE = "org.springframework.stereotype.Service"
    private const val REPOSITORY = "org.springframework.data.repository.Repository"
    private const val ENTITY = "jakarta.persistence.Entity"

    /** L1. Controller는 Repository에 의존하지 않는다. */
    val controllerShouldNotDependOnRepository: ArchRule =
        noClasses().that().areMetaAnnotatedWith(CONTROLLER)
            .should().dependOnClassesThat().areAssignableTo(REPOSITORY)
            .because("Controller는 Service만 호출한다")
            .allowEmptyShould(true)

    /** L2. Controller는 Entity에 의존하지 않는다. */
    val controllerShouldNotDependOnEntity: ArchRule =
        noClasses().that().areMetaAnnotatedWith(CONTROLLER)
            .should().dependOnClassesThat().areAnnotatedWith(ENTITY)
            .because("요청과 응답은 DTO로 한다")
            .allowEmptyShould(true)

    /** L3. Service는 Controller를 참조하지 않는다. */
    val serviceShouldNotDependOnController: ArchRule =
        noClasses().that().areMetaAnnotatedWith(SERVICE)
            .should().dependOnClassesThat().areMetaAnnotatedWith(CONTROLLER)
            .because("아래 레이어가 위 레이어를 참조하지 않는다")
            .allowEmptyShould(true)

    /** L1~L3를 한 번에 검사하고, 위반을 모두 모아 보고한다. */
    fun check(classes: JavaClasses) {
        CompositeArchRule.of(controllerShouldNotDependOnRepository)
            .and(controllerShouldNotDependOnEntity)
            .and(serviceShouldNotDependOnController)
            .check(classes)
    }
}
