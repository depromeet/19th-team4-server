package com.moun.app.domain.saju.calculation.ganji

/**
 * 사주팔자. 출생 시각을 모르면 [hour]가 null이고 여섯 글자로 본다.
 */
data class FourPillars(
    val year: Pillar,
    val month: Pillar,
    val day: Pillar,
    val hour: Pillar?,
) {
    /** 일간. 사주의 주인을 나타내는 글자다. */
    val dayMaster: HeavenlyStem get() = day.stem

    /** 있는 기둥만 연주, 월주, 일주, 시주 순서로 */
    val pillars: List<Pillar> get() = listOfNotNull(year, month, day, hour)
}
