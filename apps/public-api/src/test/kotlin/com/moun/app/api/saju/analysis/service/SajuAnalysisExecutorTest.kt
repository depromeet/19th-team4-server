package com.moun.app.api.saju.analysis.service

import com.moun.app.api.saju.analysis.config.SajuAnalysisProperties
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SajuAnalysisExecutorTest {
    private val executor = SajuAnalysisExecutor(
        SajuAnalysisProperties(concurrency = 2, queueCapacity = 1, shutdownWait = Duration.ofSeconds(1)),
    )
    private val release = CountDownLatch(1)

    @AfterEach
    fun tearDown() {
        release.countDown()
        executor.close()
    }

    @Test
    fun `동시 실행 수만큼만 돌리고 나머지는 기다리게 한다`() {
        val started = CountDownLatch(2)
        val running = AtomicInteger()
        val maxRunning = AtomicInteger()
        val blocking = {
            maxRunning.accumulateAndGet(running.incrementAndGet(), ::maxOf)
            started.countDown()
            release.await()
            running.decrementAndGet()
            Unit
        }

        repeat(3) { assertTrue(executor.submit(blocking)) }
        assertTrue(started.await(1, TimeUnit.SECONDS))

        assertEquals(2, running.get())
        assertEquals(2, maxRunning.get())
    }

    @Test
    fun `동시 실행과 대기열이 다 차면 거절하고, 자리가 나면 다시 받는다`() {
        val started = CountDownLatch(2)
        val blocking = {
            started.countDown()
            release.await()
            Unit
        }
        repeat(3) { executor.submit(blocking) }
        started.await(1, TimeUnit.SECONDS)

        assertFalse(executor.submit {})

        release.countDown()
        val done = CountDownLatch(1)
        awaitAccepted { done.countDown() }
        assertTrue(done.await(1, TimeUnit.SECONDS))
    }

    @Test
    fun `작업이 예외를 던져도 다음 작업을 돌린다`() {
        executor.submit { throw IllegalStateException("실패") }
        val done = CountDownLatch(1)

        awaitAccepted { done.countDown() }

        assertTrue(done.await(1, TimeUnit.SECONDS))
    }

    @Test
    fun `닫으면 새 작업을 거절한다`() {
        executor.close()

        assertFalse(executor.submit {})
    }

    @Test
    fun `다시 시작 기준은 분석 제한 시간보다 길어야 한다`() {
        assertThrows<IllegalArgumentException> {
            SajuAnalysisProperties(timeout = Duration.ofSeconds(60), staleAfter = Duration.ofSeconds(60))
        }
    }

    // 앞 작업이 막 끝나 자리가 비는 순간을 기다린다
    private fun awaitAccepted(task: () -> Unit) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(1)
        while (!executor.submit(task)) {
            check(System.nanoTime() < deadline) { "1초 안에 작업을 받지 않았습니다" }
            Thread.onSpinWait()
        }
    }
}
