package com.moun.app.domain.saju.calculation.rule

import com.moun.app.domain.saju.calculation.ganji.BirthInput
import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.ganji.Pillar
import java.time.MonthDay

/**
 * 외부(LLM 등)가 구한 사주팔자를 달력과 표로 검사한다.
 *
 * 월지가 절기에 맞는지는 절기 시각표가 있어야 알 수 있어 검사하지 않는다.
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

        // 일주는 달력과 자시 규칙만으로 정해지므로 틀렸으면 코드 값으로 고치고, 아래 검사도 고친 값으로 한다.
        // 23시 30분 이후 출생은 다음 날 일주라서 시주도 다음 날 일간으로 검사하게 된다.
        val expectedDay = SajuTables.dayPillar(JasiRule.dayOf(input))
        val checked = if (pillars.day == expectedDay) pillars else pillars.copy(day = expectedDay)

        val violations = buildList {
            checked.hour?.let { hour ->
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

    /** 시주의 천간이 시두법에 맞지 않는다. */
    HOUR_STEM_MISMATCH,

    /** 월주의 천간이 월두법에 맞지 않는다. */
    MONTH_STEM_MISMATCH,

    /** 입춘 무렵이 아닌데 연주가 그해의 간지가 아니다. */
    YEAR_PILLAR_MISMATCH,
}
