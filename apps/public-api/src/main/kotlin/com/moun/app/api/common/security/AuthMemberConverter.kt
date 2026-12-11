package com.moun.app.api.common.security

import org.springframework.core.convert.converter.Converter
import org.springframework.security.authentication.AbstractAuthenticationToken
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException

class AuthMemberConverter : Converter<Jwt, AbstractAuthenticationToken> {
    override fun convert(jwt: Jwt): AbstractAuthenticationToken {
        val memberId = jwt.subject?.toLongOrNull() ?: throw InvalidBearerTokenException("sub가 회원 ID가 아닌 Access Token")
        return UsernamePasswordAuthenticationToken.authenticated(AuthMember(memberId), jwt, emptyList())
    }
}
