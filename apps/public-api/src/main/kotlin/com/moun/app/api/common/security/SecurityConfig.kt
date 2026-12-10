package com.moun.app.api.common.security

import com.moun.app.support.web.error.ApiErrorResponseWriter
import jakarta.servlet.DispatcherType
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher

@Configuration(proxyBeanMethods = false)
class SecurityConfig(
    @Value("\${auth.request-authentication.enabled}")
    private val requestAuthenticationEnabled: Boolean,
) {
    @Bean
    fun securityFilterChain(http: HttpSecurity, jwtDecoder: JwtDecoder, writer: ApiErrorResponseWriter): SecurityFilterChain {
        val entryPoint = ApiAuthenticationEntryPoint(writer)
        val accessDeniedHandler = ApiAccessDeniedHandler(writer)
        http
            .csrf { it.disable() }
            .logout { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .cors {}
            .authorizeHttpRequests { requests ->
                requests.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                requests.requestMatchers(*PUBLIC_PATHS).permitAll()
                if (requestAuthenticationEnabled) {
                    requests.anyRequest().authenticated()
                } else {
                    requests.anyRequest().permitAll()
                }
            }
            .oauth2ResourceServer { resourceServer ->
                resourceServer.bearerTokenResolver(bearerTokenResolver())
                resourceServer.jwt { it.decoder(jwtDecoder).jwtAuthenticationConverter(AuthMemberConverter()) }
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
        val authPaths = PathPatternRequestMatcher.withDefaults().matcher("/auth/**")
        val delegate = DefaultBearerTokenResolver()
        // 인증 API는 만료된 Access Token이 붙어 와도 처리해야 하므로 헤더를 읽지 않는다
        return BearerTokenResolver { request -> if (authPaths.matches(request)) null else delegate.resolve(request) }
    }

    private companion object {
        val PUBLIC_PATHS = arrayOf(
            "/auth/**",
            "/actuator/health/**",
            "/actuator/prometheus",
            "/swagger-ui.html",
            "/swagger-ui/**",
            "/v3/api-docs/**",
        )
    }
}
