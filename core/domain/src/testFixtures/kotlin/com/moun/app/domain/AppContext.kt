package com.moun.app.domain

/**
 * 이 프로젝트 전체의 컨텍스트 목록과 컨텍스트 사이 의존 허용 목록. 서비스 구조 문서 3절을 따른다.
 *
 * 아키텍처 테스트(`ContextRules`, `EntityRules`)에 인자로 넘긴다.
 * 컨텍스트를 추가하거나 의존 방향을 바꾸면 이 목록과 서비스 구조 문서를 함께 고친다.
 *
 * 컨텍스트 구성이 아직 확정되지 않아 비워 둔다. 도메인을 추가할 때 함께 넣는다.
 * 목록에 없는 컨텍스트는 검사하지 않는다.
 *
 * ```
 * "member" to setOf(),
 * "wish" to setOf("member"),
 * ```
 */
object AppContext {
    /** 컨텍스트 이름 → 의존해도 되는 컨텍스트 이름 */
    val allowed: Map<String, Set<String>> = mapOf()
}
