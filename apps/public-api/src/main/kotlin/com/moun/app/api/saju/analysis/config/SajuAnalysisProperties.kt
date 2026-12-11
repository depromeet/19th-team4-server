package com.moun.app.api.saju.analysis.config

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/**
 * @property concurrency 동시에 도는 분석 수. LLM 호출량의 상한이 된다
 * @property queueCapacity 동시 실행 수를 넘었을 때 기다릴 수 있는 분석 수. 넘으면 바로 거절한다
 * @property timeout 분석 한 건(계산과 풀이)에 쓸 수 있는 시간
 * @property staleAfter 이 시간이 지나도 PENDING이면 실행이 멈춘 것으로 보고, 같은 요청 키로 다시 요청할 때 다시 시작한다
 * @property shutdownWait 앱이 꺼질 때 도는 분석을 기다리는 시간
 * @property targetYear 풀이 대상 연도
 */
@ConfigurationProperties("saju.analysis")
class SajuAnalysisProperties(
    val concurrency: Int = 4,
    val queueCapacity: Int = 20,
    val timeout: Duration = Duration.ofSeconds(20),
    val staleAfter: Duration = Duration.ofSeconds(60),
    val shutdownWait: Duration = Duration.ofSeconds(10),
    val targetYear: Int = 2027,
) {
    init {
        require(concurrency > 0) { "saju.analysis.concurrency는 1 이상입니다" }
        require(queueCapacity > 0) { "saju.analysis.queue-capacity는 1 이상입니다" }
        require(staleAfter > timeout) { "saju.analysis.stale-after는 timeout보다 길어야 합니다" }
    }
}
