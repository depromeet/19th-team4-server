package com.moun.app.domain.common.config

import com.moun.app.domain.common.time.BusinessDay
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock

/**
 * 지금 시각을 읽는 `Clock` 빈. 서비스와 [BusinessDay]는 `Clock.system...`을 직접 부르지 않고 이 빈을 주입받는다.
 * 테스트에서는 `Clock.fixed`로 바꿔 시각을 고정한다.
 *
 * 빈은 이것 하나만 둔다. 앱에서 따로 등록하면 같은 타입의 빈이 두 개가 되어 앱이 뜨지 않는다.
 */
@Configuration(proxyBeanMethods = false)
class ClockConfig {
    @Bean
    fun clock(): Clock = Clock.system(BusinessDay.ZONE)
}
