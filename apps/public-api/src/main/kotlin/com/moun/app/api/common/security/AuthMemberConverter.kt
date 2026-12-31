package com.moun.app.api.common.security

import com.moun.app.domain.member.repository.MemberRepository
import org.springframework.core.convert.converter.Converter
import org.springframework.security.authentication.AbstractAuthenticationToken
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException

class AuthMemberConverter(
    private val memberRepository: MemberRepository,
) : Converter<Jwt, AbstractAuthenticationToken> {
    override fun convert(jwt: Jwt): AbstractAuthenticationToken {
        val memberId = jwt.subject?.toLongOrNull() ?: throw InvalidBearerTokenException("sub가 회원 ID가 아닌 Access Token")
        if (!memberRepository.existsActiveById(memberId)) {
            throw InvalidBearerTokenException("없거나 탈퇴한 회원의 Access Token")
        }
        return UsernamePasswordAuthenticationToken.authenticated(AuthMember(memberId), jwt, emptyList())
    }
}
