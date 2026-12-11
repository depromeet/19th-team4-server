package com.moun.app.api.saju.analysis.service

import com.moun.app.api.saju.analysis.config.SajuAnalysisProperties
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadFactory
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * 사주 분석을 요청 스레드 밖에서 돌린다. 동시에 도는 수와 기다리는 수를 제한해 LLM 호출량에 상한을 둔다.
 *
 * 다 차면 기다리지 않고 거절한다. 요청 스레드가 막히면 다른 API까지 느려지기 때문이다.
 */
@Component
class SajuAnalysisExecutor(
    private val properties: SajuAnalysisProperties,
) : AutoCloseable {
    private val executor = ThreadPoolExecutor(
        properties.concurrency,
        properties.concurrency,
        0,
        TimeUnit.MILLISECONDS,
        ArrayBlockingQueue(properties.queueCapacity),
        NamedThreadFactory(),
        ThreadPoolExecutor.AbortPolicy(),
    )

    /**
     * 분석을 맡긴다. 작업 안에서 난 예외는 로그만 남기므로, 상태를 실패로 바꾸는 일은 작업이 직접 한다.
     *
     * @return 맡았으면 true, 다 찼거나 닫혀서 거절했으면 false
     */
    fun submit(task: () -> Unit): Boolean =
        try {
            executor.execute {
                try {
                    task()
                } catch (e: Exception) {
                    log.error("사주 분석 작업이 예외로 끝났습니다", e)
                }
            }
            true
        } catch (e: RejectedExecutionException) {
            log.warn("사주 분석 실행기가 가득 차서 거절했습니다 (동시 {}, 대기 {})", properties.concurrency, properties.queueCapacity)
            false
        }

    /** 새 작업을 받지 않고, 도는 작업을 [SajuAnalysisProperties.shutdownWait]만큼 기다린다. 못 끝낸 분석은 PENDING으로 남아 나중에 다시 시작된다 */
    override fun close() {
        executor.shutdown()
        if (!executor.awaitTermination(properties.shutdownWait.toMillis(), TimeUnit.MILLISECONDS)) {
            log.warn("사주 분석이 끝나기 전에 실행기를 닫습니다")
            executor.shutdownNow()
        }
    }

    private class NamedThreadFactory : ThreadFactory {
        private val count = AtomicInteger()

        override fun newThread(runnable: Runnable): Thread =
            Thread.ofPlatform().name("saju-analysis-${count.incrementAndGet()}").unstarted(runnable)
    }

    private companion object {
        val log = LoggerFactory.getLogger(SajuAnalysisExecutor::class.java)
    }
}
