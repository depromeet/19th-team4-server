package com.moun.app.api.saju.calculation.rule

import com.moun.app.domain.saju.calculation.ganji.BirthInput
import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.port.PillarCalculator
import com.moun.app.domain.saju.calculation.rule.PillarRule
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Component

/**
 * 사주팔자를 코드로 계산한다([PillarRule]). 사주 엔진과 같은 순서로 구해 같은 결과를 낸다.
 * LLM을 부르지 않아 시간 제한과 다시 부르기가 없다.
 */
@Component
@ConditionalOnProperty(prefix = "saju.engine", name = ["pillars"], havingValue = "rule", matchIfMissing = true)
class RulePillarCalculator : PillarCalculator {

    override val engineId = "rule:v1"

    override fun calculate(input: BirthInput): FourPillars = PillarRule.calculate(input)
}
