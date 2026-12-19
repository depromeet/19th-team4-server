package com.moun.app.api.fortune.writer

import com.moun.app.api.fortune.generatedtext.GeneratedTextChecker
import com.moun.app.api.fortune.generatedtext.ProhibitedTermPolicyProvider
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/**
 * 오늘의 운세 글에 쓰는 금지어 목록 창구와 글 검사기. 검사기와 지시문([DailyFortunePrompt])이 같은 창구에서 지금 목록을 받는다.
 *
 * 지금은 코드 상수([DailyFortuneProhibitedTerms.POLICY])를 그대로 준다. 금지어 목록을 DB로 옮길 때는 이 Provider 빈만
 * DB 구현으로 바꾼다. 검사기와 지시문은 고치지 않는다.
 */
@Configuration(proxyBeanMethods = false)
class DailyFortuneWriterConfig {
    @Bean
    fun prohibitedTermPolicyProvider(): ProhibitedTermPolicyProvider =
        ProhibitedTermPolicyProvider { DailyFortuneProhibitedTerms.POLICY }

    @Bean
    fun generatedTextChecker(prohibitedTermPolicyProvider: ProhibitedTermPolicyProvider): GeneratedTextChecker =
        GeneratedTextChecker(prohibitedTermPolicyProvider)
}
