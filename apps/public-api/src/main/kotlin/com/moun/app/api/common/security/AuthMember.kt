package com.moun.app.api.common.security

/** Controller가 `@AuthenticationPrincipal`로 받는 인증된 회원 */
data class AuthMember(
    val id: Long,
)
