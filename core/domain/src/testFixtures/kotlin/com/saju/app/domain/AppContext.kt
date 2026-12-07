package com.saju.app.domain

/**
 * 이 프로젝트 전체의 컨텍스트 목록과 컨텍스트 사이 의존 허용 목록. 서비스 구조 문서 3절을 따른다.
 *
 * 아키텍처 테스트(`ContextRules`, `EntityRules`)에 인자로 넘긴다.
 * 컨텍스트를 추가하거나 의존 방향을 바꾸면 이 목록과 서비스 구조 문서를 함께 고친다.
 */
object AppContext {
    /** 컨텍스트 이름 → 의존해도 되는 컨텍스트 이름 */
    val allowed: Map<String, Set<String>> = mapOf(
        "member" to setOf(),
        "wish" to setOf("member"),
        "saju" to setOf("member", "wish"),
        "mission" to setOf("member", "wish", "saju"),
        "growth" to setOf("member", "wish", "mission"),
        "share" to setOf("member", "wish", "growth"),
    )
}
