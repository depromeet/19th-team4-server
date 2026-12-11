package com.moun.app.domain.saju.calculation.rule

import com.moun.app.domain.saju.calculation.ganji.BirthInput
import com.moun.app.domain.saju.calculation.ganji.EarthlyBranch
import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.port.PillarCalculator
import com.moun.app.domain.saju.calculation.port.PillarCalculatorContract
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertEquals

/** 표본(사주 엔진의 검증 값 포함)을 모두 맞히는지는 계약 테스트로 확인한다 */
class PillarRuleTest : PillarCalculatorContract() {

    override fun calculator(): PillarCalculator = object : PillarCalculator {
        override val engineId = "rule:test"
        override fun calculate(input: BirthInput): FourPillars = PillarRule.calculate(input)
    }

    @Test
    fun `입춘 순간은 엔진과 초까지 같다`() {
        // 2024년 입춘: 한국 시간 2024-02-04 17:27:07
        assertEquals(Instant.parse("2024-02-04T08:27:07Z"), SolarTerms.ipchun(2024))
    }

    @Test
    fun `입춘 순간 앞뒤로 연주와 월주가 바뀐다`() {
        val date = LocalDate.of(2024, 2, 4)

        val before = PillarRule.calculate(BirthInput(date, LocalTime.of(17, 27)))
        val after = PillarRule.calculate(BirthInput(date, LocalTime.of(17, 28)))

        assertEquals("계묘 을축", "${before.year} ${before.month}")
        assertEquals("갑진 병인", "${after.year} ${after.month}")
    }

    @Test
    fun `해가 바뀌어도 입춘 전이면 앞 해이고 소한 뒤면 축월이다`() {
        val pillars = PillarRule.calculate(BirthInput(LocalDate.of(2015, 1, 8), LocalTime.of(4, 0)))

        assertEquals("갑오", pillars.year.toString())
        assertEquals(EarthlyBranch.CHUK, pillars.month.branch)
    }

    @Test
    fun `해석이 둘인 시각에 결과가 같으면 하나만 낸다`() {
        // 서머타임 시작일의 빈 시각(1988-05-08 02:30)은 기준 시각 01:00과 02:00 두 해석이 모두 축시다
        assertEquals(1, PillarRule.candidates(BirthInput(LocalDate.of(1988, 5, 8), LocalTime.of(2, 30))).size)
    }

    @Test
    fun `해석이 둘인 시각에 결과가 갈리면 이른 순간의 결과를 쓴다`() {
        // 서머타임 종료일에 두 번 있는 02:20은 기준 시각 00:50(자시, UTC+10 해석)과 01:50(축시, UTC+9 해석)으로 갈린다
        val input = BirthInput(LocalDate.of(1988, 10, 9), LocalTime.of(2, 20))
        val candidates = PillarRule.candidates(input)

        assertEquals(listOf(EarthlyBranch.JA, EarthlyBranch.CHUK), candidates.map { it.hour?.branch })
        assertEquals(candidates.first(), PillarRule.calculate(input))
    }
}
