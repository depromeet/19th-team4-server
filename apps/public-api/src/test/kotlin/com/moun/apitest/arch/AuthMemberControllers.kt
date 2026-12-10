package com.moun.apitest.arch

import com.moun.app.api.common.security.AuthMember
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

@RestController
class AuthMemberWithPrincipalController {
    @GetMapping("/fixture/with-principal")
    fun get(@AuthenticationPrincipal member: AuthMember): Long = member.id
}

@RestController
class AuthMemberWithoutPrincipalController {
    @GetMapping("/fixture/without-principal")
    fun get(member: AuthMember): Long = member.id
}
