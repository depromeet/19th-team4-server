package com.moun.app.api.common.security

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

@Configuration(proxyBeanMethods = false)
class AccessTokenConfig {
    @Bean
    fun accessTokenKey(properties: AccessTokenProperties): SecretKey = SecretKeySpec(properties.key, "HmacSHA256")

    @Bean
    fun jwtEncoder(accessTokenKey: SecretKey): JwtEncoder = NimbusJwtEncoder.withSecretKey(accessTokenKey).build()

    @Bean
    fun jwtDecoder(accessTokenKey: SecretKey): JwtDecoder =
        NimbusJwtDecoder.withSecretKey(accessTokenKey).macAlgorithm(MacAlgorithm.HS256).build()
}
