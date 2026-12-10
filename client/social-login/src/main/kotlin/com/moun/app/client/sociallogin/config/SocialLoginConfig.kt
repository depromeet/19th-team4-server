package com.moun.app.client.sociallogin.config

import com.moun.app.client.sociallogin.SocialLoginClient
import com.moun.app.client.sociallogin.apple.AppleLoginClient
import com.moun.app.client.sociallogin.kakao.KakaoLoginClient
import com.moun.app.client.sociallogin.naver.NaverLoginClient
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestTemplate
import java.net.http.HttpClient
import java.time.Duration

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(SocialLoginProperties::class)
internal class SocialLoginConfig {
    private val requestFactory = JdkClientHttpRequestFactory(
        HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build(),
    ).apply { setReadTimeout(READ_TIMEOUT) }

    @Bean
    fun kakaoLoginClient(builder: RestClient.Builder, properties: SocialLoginProperties): SocialLoginClient =
        KakaoLoginClient(builder.requestFactory(requestFactory).build(), properties.kakao)

    @Bean
    fun naverLoginClient(builder: RestClient.Builder, properties: SocialLoginProperties): SocialLoginClient =
        NaverLoginClient(builder.requestFactory(requestFactory).build(), properties.naver)

    @Bean
    fun appleLoginClient(builder: RestClient.Builder, properties: SocialLoginProperties): SocialLoginClient =
        AppleLoginClient(
            builder.requestFactory(requestFactory).build(),
            properties.apple,
            AppleLoginClient.idTokenDecoder(properties.apple.clientId, RestTemplate(requestFactory)),
        )

    companion object {
        private val CONNECT_TIMEOUT = Duration.ofSeconds(3)
        private val READ_TIMEOUT = Duration.ofSeconds(5)
    }
}
