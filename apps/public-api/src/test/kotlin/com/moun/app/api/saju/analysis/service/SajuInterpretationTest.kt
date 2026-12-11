package com.moun.app.api.saju.analysis.service

import com.moun.app.api.saju.analysis.FakeInterpretationClient
import com.moun.app.api.saju.analysis.config.SajuAnalysisProperties
import com.moun.app.api.saju.analysis.dto.CalculationResult
import com.moun.app.api.saju.analysis.dto.PillarResult
import com.moun.app.api.saju.analysis.dto.PillarsResult
import com.moun.app.api.saju.analysis.dto.WishSuggestions
import com.moun.app.api.saju.analysis.dto.YearFlowResult
import com.moun.app.domain.saju.calculation.ganji.EarthlyBranch
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import com.moun.app.domain.saju.calculation.ganji.HeavenlyStem
import com.moun.app.infra.ai.LlmRequest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import tools.jackson.databind.json.JsonMapper
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SajuInterpretationTest {
    @Test
    fun `다섯 부분을 동시에 작성하고 중복 소원은 한 번 다시 받는다`() {
        val calls = CopyOnWriteArrayList<LlmRequest>()
        val ready = CountDownLatch(5)
        val wishes = AtomicInteger()
        val client = FakeInterpretationClient { request ->
            calls += request
            ready.countDown()
            check(ready.await(2, TimeUnit.SECONDS))
            if (request.purpose.endsWith("wish-suggestions") && wishes.incrementAndGet() == 1) {
                WishSuggestions(List(3) { "같은 소원" }, List(3) { "같은 소원" })
            } else {
                null
            }
        }

        SajuInterpretation(client, JsonMapper.builder().build(), SajuAnalysisProperties()).use {
            val result = it.generate(calculation, "김하늘", null, deadline(5))
            assertEquals("고요한 수의 돌", result.gem?.title)
            assertEquals(3, result.wishSuggestions?.main?.size)
            assertEquals(2, wishes.get())
            assertEquals(6, calls.size)
            calls.forEach { call ->
                assertTrue(call.user.contains("하늘님"))
                assertFalse(call.user.contains("김하늘"))
                assertFalse(call.user.contains("birthDate"))
                assertFalse(call.user.contains("birthTime"))
            }
        }
    }

    @Test
    fun `공통 제한 시간이 지나면 진행 중인 호출들을 인터럽트한다`() {
        val started = CountDownLatch(5)
        val interrupted = CountDownLatch(5)
        val stall = CountDownLatch(1)
        val client = FakeInterpretationClient {
            started.countDown()
            try {
                stall.await()
            } catch (e: InterruptedException) {
                interrupted.countDown()
                throw e
            }
            null
        }
        try {
            SajuInterpretation(client, JsonMapper.builder().build(), SajuAnalysisProperties()).use {
                assertThrows<TimeoutException> { it.generate(calculation, "김하늘", null, deadline(1)) }
                assertEquals(0L, started.count)
                assertTrue(interrupted.await(2, TimeUnit.SECONDS))
            }
        } finally {
            stall.countDown()
        }
    }

    private fun deadline(seconds: Long): Long = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds)

    private companion object {
        val pillar = PillarResult(HeavenlyStem.IM, EarthlyBranch.SIN)
        val flow = YearFlowResult(2027, 60, List(12) { 25 + it }, 12, 1)
        val calculation = CalculationResult(
            emptyMap(), PillarsResult(pillar, pillar, pillar, null), HeavenlyStem.IM,
            mapOf(FiveElement.WATER to 6), FiveElement.FIRE, flow.copy(year = 2026), flow,
        )
    }
}
