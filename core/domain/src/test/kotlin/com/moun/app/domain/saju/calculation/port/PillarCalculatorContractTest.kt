package com.moun.app.domain.saju.calculation.port

import com.moun.app.domain.saju.calculation.ganji.BirthInput
import com.moun.app.domain.saju.calculation.ganji.FourPillars

/**
 * 계약 테스트가 구현 테스트에서 동작하는지 확인한다. 표본의 기대값을 그대로 돌려주는 계산기로 상속한다.
 */
class PillarCalculatorContractTest : PillarCalculatorContract() {
    override fun calculator(): PillarCalculator = object : PillarCalculator {
        override val engineId = "fixture:test"

        override fun calculate(input: BirthInput): FourPillars =
            PillarFixtures.all.first { it.input == input }.expected
    }
}
