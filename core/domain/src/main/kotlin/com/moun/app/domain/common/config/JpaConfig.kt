package com.moun.app.domain.common.config

import org.springframework.boot.persistence.autoconfigure.EntityScan
import org.springframework.context.annotation.Configuration
import org.springframework.data.jpa.repository.config.EnableJpaRepositories

/**
 * core:domain의 Entity와 Repository를 등록한다.
 *
 * 앱의 `@SpringBootApplication`은 자기 패키지(예: `com.moun.app.api`) 아래만 Entity와 Repository를 찾으므로,
 * 다른 모듈에 있는 `com.moun.app.domain` 아래를 따로 알려 준다.
 */
@Configuration(proxyBeanMethods = false)
@EntityScan(basePackages = ["com.moun.app.domain"])
@EnableJpaRepositories(basePackages = ["com.moun.app.domain"])
class JpaConfig
