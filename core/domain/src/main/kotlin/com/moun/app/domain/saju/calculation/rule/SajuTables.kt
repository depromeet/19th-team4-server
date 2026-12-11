package com.moun.app.domain.saju.calculation.rule

import com.moun.app.domain.saju.calculation.ganji.EarthlyBranch
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.ganji.HeavenlyStem
import com.moun.app.domain.saju.calculation.ganji.Pillar
import java.time.LocalDate

/**
 * 달력과 기둥만으로 정해지는 사주 값. 절기 순간이 필요한 값(월지, 입춘 무렵의 연주)은 [SolarTerms]와 [PillarRule]이 구한다.
 *
 * 기둥을 어느 구현이 구했든 오행 개수와 부족한 기운은 여기서 구한다. 그래서 화면의 값끼리 어긋나지 않는다.
 */
object SajuTables {

    /**
     * 1970-01-01의 일주 순번(신사, 17). 서로 독립된 기준일 세 개와 맞는다.
     * 1900-01-01 갑술, 1949-10-01 갑자, 2000-01-01 무오.
     */
    private const val EPOCH_DAY_SEXAGENARY_INDEX = 17

    /** 그날의 일주(일진). 날짜 차이를 60으로 나눈 나머지로 정해진다. 출생 일주를 구할 날짜는 [JasiRule.dayOf]로 정한다. */
    fun dayPillar(date: LocalDate): Pillar =
        Pillar.ofSexagenary(Math.floorMod(date.toEpochDay() + EPOCH_DAY_SEXAGENARY_INDEX, Pillar.SEXAGENARY_SIZE.toLong()).toInt())

    /** 그해의 간지. 사주에서 해는 입춘에 바뀌므로, 입춘 전에 태어났으면 앞 해의 값을 써야 한다. 1984년이 갑자년이다. */
    fun yearPillar(year: Int): Pillar = Pillar.ofSexagenary(year - 1984)

    /**
     * 시두법. 일간과 시지로 시주의 천간이 정해진다.
     * 일간이 갑·기면 자시가 갑자, 을·경이면 병자, 병·신이면 무자, 정·임이면 경자, 무·계면 임자에서 시작한다.
     */
    fun hourStem(dayStem: HeavenlyStem, hourBranch: EarthlyBranch): HeavenlyStem =
        HeavenlyStem.of(dayStem.ordinal % 5 * 2 + hourBranch.ordinal)

    /**
     * 월두법. 연간과 월지로 월주의 천간이 정해진다. 사주의 한 해는 인월에서 시작한다.
     * 연간이 갑·기면 인월이 병인, 을·경이면 무인, 병·신이면 경인, 정·임이면 임인, 무·계면 갑인이다.
     */
    fun monthStem(yearStem: HeavenlyStem, monthBranch: EarthlyBranch): HeavenlyStem {
        val monthsFromIn = Math.floorMod(monthBranch.ordinal - EarthlyBranch.IN.ordinal, EarthlyBranch.entries.size)
        return HeavenlyStem.of(yearStem.ordinal % 5 * 2 + 2 + monthsFromIn)
    }

    /** 오행 개수. 천간과 지지의 오행을 한 글자에 하나씩 센다. 시주가 없으면 여섯 글자로 센다. 개수가 0인 오행도 담는다. */
    fun fiveElements(pillars: FourPillars): Map<FiveElement, Int> {
        val counts = pillars.pillars
            .flatMap { listOf(it.stem.element, it.branch.element) }
            .groupingBy { it }
            .eachCount()
        return FiveElement.entries.associateWith { counts[it] ?: 0 }
    }

    /**
     * 부족한 기운. 개수가 가장 적은 오행이다.
     * 가장 적은 오행이 여럿이면 [FiveElement]의 선언 순서(목 → 화 → 토 → 금 → 수)에서 앞의 것을 고른다.
     */
    fun lackingElement(pillars: FourPillars): FiveElement {
        val counts = fiveElements(pillars)
        return FiveElement.entries.minBy { counts.getValue(it) }
    }
}
