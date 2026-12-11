package com.moun.app.domain.saju.calculation.rule

import com.moun.app.domain.saju.calculation.ganji.BirthInput
import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.ganji.Pillar
import java.time.Instant
import java.time.LocalTime

/**
 * 출생 정보로 사주팔자를 계산한다. 사주 엔진과 같은 순서로 구해 같은 결과를 낸다.
 *
 * - 연주: 출생 순간이 그해 입춘 전이면 앞 해의 간지
 * - 월주: 출생 순간 이하인 가장 늦은 절의 월지, 천간은 월두법
 * - 일주: 기준 시각(UTC+8:30)으로 23시부터 다음 날([JasiRule])
 * - 시주: 기준 시각의 시지, 천간은 일간으로 정한 시두법
 * - 시각을 모르면 일주는 입력한 날짜 그대로이고, 연주와 월주는 그날 정오 순간으로 정한다. 시주는 없다.
 */
object PillarRule {

    /**
     * 사주팔자를 구한다.
     *
     * 서머타임 전환 시각처럼 해석이 둘인데 결과가 갈리면 이른 순간의 결과를 쓴다. 두 해석의 결과는 [candidates]로 볼 수 있다.
     */
    fun calculate(input: BirthInput): FourPillars = candidates(input).first()

    /** 해석마다 구한 사주팔자(이른 순, 같은 결과는 하나로). 보통은 하나다 */
    fun candidates(input: BirthInput): List<FourPillars> {
        val time = input.birthTime
        if (time == null) {
            val noon = JasiRule.instantsOf(input.solarDate, LocalTime.NOON).first()
            val year = yearPillar(noon)
            return listOf(FourPillars(year, monthPillar(year, noon), SajuTables.dayPillar(input.solarDate), null))
        }
        return JasiRule.instantsOf(input.solarDate, time).map { instant ->
            val reference = JasiRule.referenceTime(instant)
            val year = yearPillar(instant)
            val day = SajuTables.dayPillar(JasiRule.dayOf(reference))
            val hourBranch = JasiRule.hourBranch(reference)
            FourPillars(year, monthPillar(year, instant), day, Pillar(SajuTables.hourStem(day.stem, hourBranch), hourBranch))
        }.distinct()
    }

    private fun yearPillar(instant: Instant): Pillar = SajuTables.yearPillar(SolarTerms.sajuYear(instant))

    private fun monthPillar(year: Pillar, instant: Instant): Pillar {
        val branch = SolarTerms.monthBranch(instant)
        return Pillar(SajuTables.monthStem(year.stem, branch), branch)
    }
}
