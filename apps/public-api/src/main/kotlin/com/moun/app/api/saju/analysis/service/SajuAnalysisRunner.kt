package com.moun.app.api.saju.analysis.service

import com.moun.app.api.saju.analysis.config.SajuAnalysisProperties
import com.moun.app.api.saju.analysis.dto.CalculationResult
import com.moun.app.api.saju.calculation.SajuCalculation
import com.moun.app.domain.saju.entity.AnalysisStatus
import com.moun.app.domain.saju.repository.SajuAnalysisRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper
import java.time.Clock
import java.time.LocalDateTime
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * 실행기 안에서 분석 한 건을 돌린다. 저장된 입력으로 계산하고 결과를 저장한다.
 *
 * 결과는 이 실행이 아직 최신(attempt가 같음)일 때만 쓴다. 그사이 다시 시작됐으면 조용히 손을 뗀다.
 */
@Component
class SajuAnalysisRunner(
    private val repository: SajuAnalysisRepository,
    private val calculation: SajuCalculation,
    private val properties: SajuAnalysisProperties,
    private val clock: Clock,
    private val jsonMapper: JsonMapper,
    private val interpretation: SajuInterpretation,
    private val completion: SajuAnalysisCompletion,
) : AutoCloseable {
    // 제한 시간을 넘기면 기다리기를 멈추고 끊을 수 있도록 계산은 따로 돌린다
    private val calculationThreads: ExecutorService = Executors.newVirtualThreadPerTaskExecutor()

    fun run(id: Long, attempt: Int) {
        val started = System.nanoTime()
        val deadline = started + properties.timeout.toNanos()
        try {
            val analysis = repository.findById(id).orElseThrow()
            if (analysis.attempt != attempt || analysis.status != AnalysisStatus.PENDING) return
            val birth = analysis.inputSnapshot.toInput().toBirthInput()
            val chart = withinDeadline(deadline) { calculation.chart(birth, analysis.targetYear) }

            val interpreted = interpretation.generate(
                CalculationResult.of(chart), analysis.inputSnapshot.name, analysis.concernCategory, deadline,
            )
            val result = jsonMapper.writeValueAsString(interpreted)
            if (System.nanoTime() - deadline >= 0) throw TimeoutException()
            if (!completion.complete(id, attempt, analysis.memberId, result, now())) {
                log.info("사주 분석이 다른 실행으로 넘어가 결과를 쓰지 않습니다: id={}, attempt={}", id, attempt)
            }
        } catch (e: Exception) {
            log.warn("사주 분석 실패: id={}, attempt={}, error={}", id, attempt, e.javaClass.simpleName)
            repository.fail(id, attempt, now())
            if (e is InterruptedException) Thread.currentThread().interrupt()
        } finally {
            log.info("사주 분석 실행 시간: id={}, attempt={}, elapsedMs={}",
                id, attempt, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started))
        }
    }

    private fun <T> withinDeadline(deadline: Long, block: () -> T): T {
        val future = calculationThreads.submit(Callable(block))
        return try {
            future.get(deadline - System.nanoTime(), TimeUnit.NANOSECONDS)
        } catch (e: TimeoutException) {
            throw TimeoutException("사주 분석이 ${properties.timeout.toSeconds()}초 안에 끝나지 않았습니다")
        } catch (e: ExecutionException) {
            throw (e.cause as? Exception) ?: e
        } finally {
            future.cancel(true)
        }
    }

    private fun now(): LocalDateTime = LocalDateTime.now(clock)

    override fun close() {
        calculationThreads.shutdownNow()
    }

    private companion object {
        val log = LoggerFactory.getLogger(SajuAnalysisRunner::class.java)
    }
}
