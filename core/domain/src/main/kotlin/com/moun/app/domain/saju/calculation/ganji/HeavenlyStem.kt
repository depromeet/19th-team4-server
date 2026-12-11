package com.moun.app.domain.saju.calculation.ganji

/** 천간 10개. 선언 순서가 갑(0)부터 계(9)까지의 순번이다. */
enum class HeavenlyStem(val korean: String, val element: FiveElement) {
    GAP("갑", FiveElement.WOOD),
    EUL("을", FiveElement.WOOD),
    BYEONG("병", FiveElement.FIRE),
    JEONG("정", FiveElement.FIRE),
    MU("무", FiveElement.EARTH),
    GI("기", FiveElement.EARTH),
    GYEONG("경", FiveElement.METAL),
    SIN("신", FiveElement.METAL),
    IM("임", FiveElement.WATER),
    GYE("계", FiveElement.WATER),
    ;

    /** 순번이 짝수(갑, 병, 무, 경, 임)면 양이다. */
    val yinYang: YinYang get() = if (ordinal % 2 == 0) YinYang.YANG else YinYang.YIN

    companion object {
        fun of(index: Int): HeavenlyStem = entries[Math.floorMod(index, entries.size)]

        fun fromKorean(korean: String): HeavenlyStem =
            entries.firstOrNull { it.korean == korean }
                ?: throw IllegalArgumentException("천간이 아닙니다: $korean")
    }
}
