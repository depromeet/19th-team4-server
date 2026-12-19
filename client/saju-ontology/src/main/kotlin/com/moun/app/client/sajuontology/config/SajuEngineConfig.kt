package com.moun.app.client.sajuontology.config

import com.moun.app.client.sajuontology.HttpSajuEngineClient
import com.moun.app.client.sajuontology.SajuEngineClient
import com.moun.app.client.sajuontology.StubSajuEngineClient
import org.slf4j.LoggerFactory
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.env.Environment
import org.springframework.core.env.Profiles
import org.springframework.web.client.RestClient

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(SajuEngineProperties::class)
internal class SajuEngineConfig {

    @Bean
    fun sajuEngineClient(builder: RestClient.Builder, properties: SajuEngineProperties, environment: Environment): SajuEngineClient {
        check(properties.mode, properties.baseUrl, environment.acceptsProfiles(Profiles.of(PROD_PROFILE)))
        return when (properties.mode) {
            SajuEngineProperties.Mode.STUB -> {
                log.info("사주 엔진 stub을 씁니다. 실제 엔진을 부르지 않습니다")
                StubSajuEngineClient(properties.serviceStandard)
            }
            SajuEngineProperties.Mode.HTTP -> HttpSajuEngineClient.create(builder, properties)
        }
    }

    companion object {
        private val log = LoggerFactory.getLogger(SajuEngineConfig::class.java)
        const val PROD_PROFILE = "prod"

        /** 운영에서 가짜 응답을 내거나 주소 없이 뜨지 않게 막는다 */
        fun check(mode: SajuEngineProperties.Mode, baseUrl: String?, prod: Boolean) {
            check(!(prod && mode == SajuEngineProperties.Mode.STUB)) { "운영 프로필에서는 saju-engine.mode를 stub으로 둘 수 없습니다" }
            check(!(mode == SajuEngineProperties.Mode.HTTP && baseUrl.isNullOrBlank())) { "saju-engine.mode가 http인데 saju-engine.base-url이 비어 있습니다" }
        }
    }
}
