package com.moun.app.domain.saju.calculation.rule

import com.moun.app.domain.saju.calculation.ganji.BirthInput
import com.moun.app.domain.saju.calculation.ganji.EarthlyBranch
import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.ganji.Pillar
import java.time.MonthDay

/**
 * 다른 구현(온톨로지 등)이 구한 사주팔자를 달력과 표로 검사한다. 이 앱의 기둥은 [PillarRule]이 구한다.
 *
 * 절기 순간까지 대조하지는 않는다. 월지는 월두법으로 천간만 맞는지 보고, 입춘 무렵에는 연주를 검사하지 않는다.
 * 그래서 절기 경계에 태어난 사람의 월주가 틀려도 월두법만 맞으면 통과한다.
 */
object PillarValidator {

    /** 해마다 입춘은 이 기간 안에 있다. 이 기간에 태어났으면 연주를 검사하지 않는다. */
    private val IPCHUN_FROM: MonthDay = MonthDay.of(2, 2)
    private val IPCHUN_TO: MonthDay = MonthDay.of(2, 6)

    fun validate(input: BirthInput, pillars: FourPillars): PillarValidation {
        if (!pillars.pillars.all { it.isSexagenary }) {
            return PillarValidation.Failed(listOf(PillarViolation.NOT_SEXAGENARY))
        }
        if ((input.birthTime == null) != (pillars.hour == null)) {
            return PillarValidation.Failed(listOf(PillarViolation.HOUR_PRESENCE_MISMATCH))
        }

        // 일주와 시지는 출생 시각만으로 정해진다. 일주가 틀렸으면 코드 값으로 고치고, 아래 검사도 고친 값으로 한다.
        // 기준 시각 23시 이후 출생은 다음 날 일주라서 시주도 다음 날 일간으로 검사하게 된다.
        val expected = expectedDayAndHour(input, pillars)
        val checked = if (pillars.day == expected.day) pillars else pillars.copy(day = expected.day)

        val violations = buildList {
            checked.hour?.let { hour ->
                if (expected.hourBranch != null && hour.branch != expected.hourBranch) add(PillarViolation.HOUR_BRANCH_MISMATCH)
                if (hour.stem != SajuTables.hourStem(checked.day.stem, hour.branch)) add(PillarViolation.HOUR_STEM_MISMATCH)
            }
            if (checked.month.stem != SajuTables.monthStem(checked.year.stem, checked.month.branch)) {
                add(PillarViolation.MONTH_STEM_MISMATCH)
            }
            expectedYearPillar(input)?.let { expected ->
                if (checked.year != expected) add(PillarViolation.YEAR_PILLAR_MISMATCH)
            }
        }

        return if (violations.isEmpty()) {
            PillarValidation.Passed(checked, dayCorrected = checked.day != pillars.day)
        } else {
            PillarValidation.Failed(violations)
        }
    }

    private data class DayAndHour(val day: Pillar, val hourBranch: EarthlyBranch?)

    /**
     * 출생 시각으로 정해지는 일주와 시지. 시각을 모르면 입력한 날짜의 일주이고 시지는 없다.
     * 서머타임 전환 시각처럼 해석이 둘이면 받은 기둥과 맞는 쪽을, 둘 다 아니면 이른 쪽을 쓴다.
     */
    private fun expectedDayAndHour(input: BirthInput, pillars: FourPillars): DayAndHour {
        val references = JasiRule.referenceTimes(input)
        if (references.isEmpty()) return DayAndHour(SajuTables.dayPillar(input.solarDate), null)

        val candidates = references.map { DayAndHour(SajuTables.dayPillar(JasiRule.dayOf(it)), JasiRule.hourBranch(it)) }
        return candidates.firstOrNull { it.day == pillars.day && it.hourBranch == pillars.hour?.branch }
            ?: candidates.firstOrNull { it.day == pillars.day }
            ?: candidates.first()
    }

    /** 입춘 무렵이 아니면 연주는 달력으로 정해진다. 입춘 전(1월 1일~2월 1일)은 앞 해다. 입춘 무렵이면 null. */
    private fun expectedYearPillar(input: BirthInput): Pillar? {
        val monthDay = MonthDay.from(input.solarDate)
        return when {
            monthDay < IPCHUN_FROM -> SajuTables.yearPillar(input.solarDate.year - 1)
            monthDay > IPCHUN_TO -> SajuTables.yearPillar(input.solarDate.year)
            else -> null
        }
    }
}

sealed interface PillarValidation {
    /**
     * 검사를 통과했다.
     *
     * @property pillars 일주를 고쳤다면 고친 값이 담긴 사주팔자. 이 값을 쓴다.
     * @property dayCorrected 받은 일주가 틀려서 코드 값으로 고쳤는지
     */
    data class Passed(val pillars: FourPillars, val dayCorrected: Boolean) : PillarValidation

    /** 검사에 걸렸다. 다시 계산할지는 호출하는 쪽이 정한다. */
    data class Failed(val violations: List<PillarViolation>) : PillarValidation
}

enum class PillarViolation {
    /** 60갑자에 없는 기둥이 있다. 이때는 다른 검사를 하지 않는다. */
    NOT_SEXAGENARY,

    /** 출생 시각이 있는데 시주가 없거나, 출생 시각이 없는데 시주가 있다. */
    HOUR_PRESENCE_MISMATCH,

    /** 시주의 지지가 출생 시각의 시진이 아니다. */
    HOUR_BRANCH_MISMATCH,

    /** 시주의 천간이 시두법에 맞지 않는다. */
    HOUR_STEM_MISMATCH,

    /** 월주의 천간이 월두법에 맞지 않는다. */
    MONTH_STEM_MISMATCH,

    /** 입춘 무렵이 아닌데 연주가 그해의 간지가 아니다. */
    YEAR_PILLAR_MISMATCH,
}
