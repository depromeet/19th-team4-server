package com.moun.app.domain

/**
 * 이 프로젝트 전체의 컨텍스트 목록과 컨텍스트 사이 의존 허용 목록.
 *
 * 아키텍처 테스트(`ContextRules`, `EntityRules`)에 인자로 넘긴다.
 * 컨텍스트를 추가하거나 의존 방향을 바꾸면 이 목록을 함께 고친다.
 *
 * 코드가 아직 없는 컨텍스트도 미리 넣는다.
 * 패키지가 생기기 전에는 검사할 클래스가 없어 빌드에 영향이 없고, 허용 목록의 순환 검사는 바로 동작한다.
 * 목록에 없는 컨텍스트(예: `common`)는 검사하지 않는다.
 */
object AppContext {
    /** 컨텍스트 이름 → 의존해도 되는 컨텍스트 이름 */
    val allowed: Map<String, Set<String>> = mapOf(
        "member" to setOf(),
        "auth" to setOf("member"),
        "saju" to setOf("member"),
        "fortune" to setOf("member", "saju"),
        "wish" to setOf("member", "saju"),
        // 개운법 설명이 오늘의 운세와 어떻게 이어지는지 말해야 해서 fortune을 의존한다
        "mission" to setOf("member", "saju", "wish", "fortune"),
        // 소원과 개운법이 발행한 이벤트를 받아 돌을 만든다. wish, mission은 stone을 의존하지 않는다
        "stone" to setOf("member", "wish", "mission"),
    )

    /** `api`에서는 회원 탈퇴가 모든 컨텍스트의 기록을 지워야 해서 member가 나머지 전부를 의존한다 */
    val apiAllowed: Map<String, Set<String>> = allowed + ("member" to allowed.keys - "member")
}
