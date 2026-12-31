package com.moun.app.support.testsupport.arch

import com.tngtech.archunit.core.domain.JavaClasses
import com.tngtech.archunit.lang.ArchRule
import com.tngtech.archunit.lang.CompositeArchRule
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses

/**
 * 컨텍스트 사이의 의존 규칙.
 *
 * 컨텍스트는 `{basePackage}.{모듈}.{컨텍스트}..` 패키지로 판별한다.
 * 예를 들어 `com.moun.app.domain.wish..`와 `com.moun.app.api.wish..`는 모두 `wish` 컨텍스트다.
 * 허용 목록에 `member.withdrawal`처럼 하위 패키지를 적으면 `member`와 따로 검사한다. `member`만 허용된 컨텍스트는 이 패키지에 의존할 수 없다.
 * 하위 패키지의 허용 목록에는 상위 컨텍스트도 적는다.
 * 컨텍스트 목록과 허용 목록은 이 모듈이 모르는 프로젝트 지식이라 인자로 받는다.
 */
object ContextRules {
    const val DEFAULT_BASE_PACKAGE = "com.moun.app"

    /**
     * C1. 컨텍스트는 허용 목록에 있는 컨텍스트에만 의존한다.
     *
     * 컨텍스트별 규칙을 모아 한 번에 검사하고, 모든 컨텍스트의 위반을 함께 보고한다.
     *
     * @param allowed 컨텍스트 이름 → 의존해도 되는 컨텍스트 이름
     */
    fun check(
        classes: JavaClasses,
        allowed: Map<String, Set<String>>,
        basePackage: String = DEFAULT_BASE_PACKAGE,
    ) {
        val rules: List<ArchRule> = allowed.mapNotNull { (context, deps) ->
            val forbidden = (allowed.keys - deps - context).map { "$basePackage.*.$it.." }
            if (forbidden.isEmpty()) return@mapNotNull null
            val nested = allowed.keys.filter { it.startsWith("$context.") }.map { "$basePackage.*.$it.." }

            noClasses().that().resideInAPackage("$basePackage.*.$context..")
                .and().resideOutsideOfPackages(*nested.toTypedArray())
                .should().dependOnClassesThat().resideInAnyPackage(*forbidden.toTypedArray())
                .because("$context 컨텍스트는 ${deps.ifEmpty { setOf("없음") }.joinToString()}에만 의존할 수 있다")
                .allowEmptyShould(true)
        }
        if (rules.isEmpty()) return

        CompositeArchRule.of(rules).check(classes)
    }

    /**
     * 허용 목록 자체를 검사한다. 허용 목록에 순환이 없으면 C1을 지키는 코드에도 순환이 없다(C2).
     *
     * - 허용 목록에 없는 컨텍스트를 의존 대상으로 적지 않았는지
     * - 자기 자신을 의존 대상으로 적지 않았는지
     * - 순환이 없는지
     */
    fun checkAllowedList(allowed: Map<String, Set<String>>) {
        allowed.forEach { (context, deps) ->
            val unknown = deps - allowed.keys
            if (unknown.isNotEmpty()) {
                throw AssertionError("$context 컨텍스트가 목록에 없는 컨텍스트에 의존한다: $unknown")
            }
            if (context in deps) {
                throw AssertionError("$context 컨텍스트가 자기 자신을 의존 대상으로 적었다")
            }
        }
        findCycle(allowed)?.let { cycle ->
            throw AssertionError("컨텍스트 의존에 순환이 있다: ${cycle.joinToString(" -> ")}")
        }
    }

    private fun findCycle(allowed: Map<String, Set<String>>): List<String>? {
        val visited = mutableSetOf<String>()
        val path = ArrayDeque<String>()

        fun visit(context: String): List<String>? {
            if (context in path) return path.dropWhile { it != context } + context
            if (!visited.add(context)) return null
            path.addLast(context)
            allowed[context].orEmpty().sorted().forEach { dep -> visit(dep)?.let { return it } }
            path.removeLast()
            return null
        }

        return allowed.keys.sorted().firstNotNullOfOrNull { visit(it) }
    }
}
