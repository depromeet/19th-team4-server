package com.saju.app.support.testsupport.arch

import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.core.domain.JavaClasses
import com.tngtech.archunit.core.domain.JavaMember
import com.tngtech.archunit.core.domain.JavaType
import com.tngtech.archunit.lang.ArchCondition
import com.tngtech.archunit.lang.ConditionEvents
import com.tngtech.archunit.lang.SimpleConditionEvent
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes

/**
 * E1. Entity는 다른 컨텍스트의 Entity를 JPA 연관관계로 참조하지 않는다. ID로만 참조한다.
 *
 * 필드와 getter에 붙은 연관관계 어노테이션(`@ManyToOne`, `@OneToMany`, `@OneToOne`, `@ManyToMany`)을 본다.
 * `List<Wish>`처럼 제네릭 타입 인자에 있는 Entity도 검사한다.
 * `@MappedSuperclass` 같은 부모 클래스에서 물려받은 연관관계도 검사한다.
 */
object EntityRules {
    private const val ENTITY = "jakarta.persistence.Entity"
    private val RELATIONS = listOf("ManyToOne", "OneToMany", "OneToOne", "ManyToMany")
        .map { "jakarta.persistence.$it" }

    /**
     * @param contexts 이 프로젝트의 컨텍스트 이름
     */
    fun check(
        classes: JavaClasses,
        contexts: Set<String>,
        basePackage: String = ContextRules.DEFAULT_BASE_PACKAGE,
    ) {
        classes().that().areAnnotatedWith(ENTITY)
            .should(notReferenceEntitiesOfOtherContexts(contexts, basePackage))
            .because("다른 컨텍스트의 Entity는 ID로만 참조한다")
            .allowEmptyShould(true)
            .check(classes)
    }

    private fun notReferenceEntitiesOfOtherContexts(contexts: Set<String>, basePackage: String) =
        object : ArchCondition<JavaClass>("JPA 연관관계로 다른 컨텍스트의 Entity를 참조하지 않는다") {
            override fun check(entity: JavaClass, events: ConditionEvents) {
                val ownContext = contextOf(entity, contexts, basePackage) ?: return
                val relations: List<Pair<JavaMember, JavaType>> =
                    entity.allFields.filter { it.hasRelation() }.map { it to it.type } +
                        entity.allMethods.filter { it.hasRelation() }.map { it to it.returnType }

                relations.forEach { (member, type) ->
                    type.allInvolvedRawTypes
                        .filter { it.isAnnotatedWith(ENTITY) }
                        .forEach { target ->
                            val targetContext = contextOf(target, contexts, basePackage)
                            if (targetContext != null && targetContext != ownContext) {
                                val message = "${entity.simpleName}: ${member.fullName}이 $targetContext 컨텍스트의 Entity " +
                                    "${target.simpleName}을 JPA 연관관계로 참조한다"
                                events.add(SimpleConditionEvent.violated(member, message))
                            }
                        }
                }
            }
        }

    private fun JavaMember.hasRelation() = RELATIONS.any { isAnnotatedWith(it) }

    private fun contextOf(javaClass: JavaClass, contexts: Set<String>, basePackage: String): String? {
        val prefix = "$basePackage."
        if (!javaClass.packageName.startsWith(prefix)) return null
        // {basePackage}.{모듈}.{컨텍스트}..
        val segments = javaClass.packageName.removePrefix(prefix).split(".")
        return segments.getOrNull(1)?.takeIf { it in contexts }
    }
}
