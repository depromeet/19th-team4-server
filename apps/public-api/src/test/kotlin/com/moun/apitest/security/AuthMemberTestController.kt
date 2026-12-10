package com.moun.apitest.security

import com.moun.app.api.common.security.AuthMember
import com.moun.app.support.web.response.ApiResult
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

@RestController
class AuthMemberTestController {
    @GetMapping(PATH)
    fun authMember(@AuthenticationPrincipal member: AuthMember?): ApiResult<Long?> = ApiResult.ok(member?.id)

    companion object {
        const val PATH = "/test/auth-member"
    }
}
