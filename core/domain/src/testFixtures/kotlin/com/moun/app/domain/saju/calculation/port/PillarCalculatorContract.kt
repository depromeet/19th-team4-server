package com.moun.app.domain.saju.calculation.port

import com.moun.app.domain.saju.calculation.rule.PillarValidation
import com.moun.app.domain.saju.calculation.rule.PillarValidator
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.TestFactory
import kotlin.test.assertEquals

/**
 * [PillarCalculator] 구현이 지켜야 할 기준. 구현의 테스트가 상속해 [calculator]만 채운다.
 *
 * ```
 * class LlmPillarCalculatorTest : PillarCalculatorContract() {
 *     override fun calculator() = LlmPillarCalculator(...)
 * }
 * ```
 */
abstract class PillarCalculatorContract {

    protected abstract fun calculator(): PillarCalculator

    @TestFactory
    fun `표본의 사주팔자를 모두 맞힌다`(): List<DynamicTest> {
        val calculator = calculator()
        return PillarFixtures.all.map { fixture ->
            dynamicTest(fixture.name) {
                assertEquals(fixture.expected, calculator.calculate(fixture.input))
            }
        }
    }

    @TestFactory
    fun `구한 사주팔자는 검사를 통과한다`(): List<DynamicTest> {
        val calculator = calculator()
        return PillarFixtures.all.map { fixture ->
            dynamicTest(fixture.name) {
                val result = PillarValidator.validate(fixture.input, calculator.calculate(fixture.input))
                assertEquals(PillarValidation.Passed::class, result::class, "검사 결과: $result")
            }
        }
    }
}
