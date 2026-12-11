package com.moun.app.domain.saju.calculation.ganji

/** 지지 12개. 선언 순서가 자(0)부터 해(11)까지의 순번이다. */
enum class EarthlyBranch(val korean: String, val element: FiveElement) {
    JA("자", FiveElement.WATER),
    CHUK("축", FiveElement.EARTH),
    IN("인", FiveElement.WOOD),
    MYO("묘", FiveElement.WOOD),
    JIN("진", FiveElement.EARTH),
    SA("사", FiveElement.FIRE),
    O("오", FiveElement.FIRE),
    MI("미", FiveElement.EARTH),
    SIN("신", FiveElement.METAL),
    YU("유", FiveElement.METAL),
    SUL("술", FiveElement.EARTH),
    HAE("해", FiveElement.WATER),
    ;

    /** 순번이 짝수(자, 인, 진, 오, 신, 술)면 양이다. 60갑자는 음양이 같은 천간과 지지끼리만 짝을 이룬다. */
    val yinYang: YinYang get() = if (ordinal % 2 == 0) YinYang.YANG else YinYang.YIN

    companion object {
        fun of(index: Int): EarthlyBranch = entries[Math.floorMod(index, entries.size)]

        fun fromKorean(korean: String): EarthlyBranch =
            entries.firstOrNull { it.korean == korean }
                ?: throw IllegalArgumentException("지지가 아닙니다: $korean")
    }
}
