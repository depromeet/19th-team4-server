package com.moun.app.api.common.security

import com.moun.app.domain.member.repository.MemberRepository
import com.moun.app.support.web.error.ApiErrorResponseWriter
import jakarta.servlet.DispatcherType
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher
import org.springframework.security.web.util.matcher.OrRequestMatcher
import org.springframework.security.web.util.matcher.RequestMatcher

@Configuration(proxyBeanMethods = false)
class SecurityConfig {
    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        jwtDecoder: JwtDecoder,
        writer: ApiErrorResponseWriter,
        memberRepository: MemberRepository,
    ): SecurityFilterChain {
        val entryPoint = ApiAuthenticationEntryPoint(writer)
        val accessDeniedHandler = ApiAccessDeniedHandler(writer)
        http
            .csrf { it.disable() }
            .logout { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .cors {}
            // HSTS는 HTTPS를 받는 Nginx가 붙인다. 앱도 붙이면 먼저 온 앱의 값을 브라우저가 따라 Nginx 설정이 무시된다
            .headers { headers -> headers.httpStrictTransportSecurity { it.disable() } }
            .authorizeHttpRequests { requests ->
                requests.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                requests.requestMatchers(publicPaths).permitAll()
                requests.anyRequest().authenticated()
            }
            .oauth2ResourceServer { resourceServer ->
                resourceServer.bearerTokenResolver(bearerTokenResolver())
                resourceServer.jwt { it.decoder(jwtDecoder).jwtAuthenticationConverter(AuthMemberConverter(memberRepository)) }
                resourceServer.authenticationEntryPoint(entryPoint)
                resourceServer.accessDeniedHandler(accessDeniedHandler)
            }
            .exceptionHandling {
                it.authenticationEntryPoint(entryPoint)
                it.accessDeniedHandler(accessDeniedHandler)
            }
        return http.build()
    }

    private fun bearerTokenResolver(): BearerTokenResolver {
        val delegate = DefaultBearerTokenResolver()
        // 공개 경로는 만료된 Access Token이 붙어 와도 처리해야 하므로 헤더를 읽지 않는다
        return BearerTokenResolver { request -> if (publicPaths.matches(request)) null else delegate.resolve(request) }
    }

    private companion object {
        val publicPaths: RequestMatcher = OrRequestMatcher(
            listOf(
                "/auth/**",
                "/saju/analyses/**",
                "/actuator/health/**",
                "/actuator/prometheus",
                "/swagger-ui.html",
                "/swagger-ui/**",
                "/v3/api-docs/**",
            ).map { PathPatternRequestMatcher.withDefaults().matcher(it) },
        )
    }
}
