package com.moun.app.api.saju.calculation.rule

import com.moun.app.domain.saju.calculation.port.PillarCalculator
import com.moun.app.domain.saju.calculation.port.PillarCalculatorContract

/** 표본(사주 엔진 검증 값 포함)을 모두 맞히고 검사를 통과하는지 계약 테스트로 확인한다 */
class RulePillarCalculatorTest : PillarCalculatorContract() {
    override fun calculator(): PillarCalculator = RulePillarCalculator()
}
