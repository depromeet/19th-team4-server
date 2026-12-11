package com.moun.app.api.saju.calculation.llm

import com.moun.app.api.saju.calculation.SajuCalculation
import com.moun.app.domain.saju.calculation.ganji.BirthInput
import com.moun.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertEquals

/**
 * 실제 LLM으로 흐름 점수를 계산한다. 기둥은 코드로 계산한다. 비용이 들어 기본 실행에서 빠진다. 프롬프트를 바꾸면 직접 돌린다.
 *
 * ```
 * ANTHROPIC_API_KEY=... ./gradlew :apps:public-api:test -PllmTests --tests '*LlmCalculatorLlmTest*'
 * ```
 */
@Tag("llm")
@EnabledIfEnvironmentVariable(named = "ANTHROPIC_API_KEY", matches = ".+")
@SpringBootTest
@ImportTestcontainers(MySqlTestContainer::class)
class LlmCalculatorLlmTest {

    @Autowired
    lateinit var sajuCalculation: SajuCalculation

    @Test
    fun `사주 분석에 쓸 계산 값을 만든다`() {
        val chart = sajuCalculation.chart(BirthInput(LocalDate.of(1992, 7, 20), LocalTime.of(0, 30)), targetYear = 2027)

        assertEquals(2026, chart.pastYear.year)
        assertEquals(2027, chart.targetYear.year)
        assertEquals(mapOf("pillars" to "rule:v1", "flow" to "llm:v1"), chart.engines)
    }
}
