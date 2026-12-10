package com.moun.app.domain.saju.calculation.ganji

/**
 * 기둥 하나(천간 + 지지). 예: 갑자, 병인.
 *
 * 60갑자에 없는 조합(예: 갑축)도 만들 수 있다. LLM이나 외부 계산이 준 값을 그대로 담은 뒤
 * `PillarValidator`가 걸러 내기 위해서다. 60갑자 안의 값인지는 [isSexagenary]로 확인한다.
 */
data class Pillar(
    val stem: HeavenlyStem,
    val branch: EarthlyBranch,
) {
    /** 천간과 지지의 음양이 같아야 60갑자에 있는 조합이다. */
    val isSexagenary: Boolean get() = stem.yinYang == branch.yinYang

    /** 60갑자에서의 순번(갑자 0 ~ 계해 59). 60갑자에 없는 조합이면 예외. */
    val sexagenaryIndex: Int
        get() {
            check(isSexagenary) { "60갑자에 없는 기둥입니다: $this" }
            // 순번 i는 i ≡ 천간 순번 (mod 10), i ≡ 지지 순번 (mod 12)를 만족한다. 6 ≡ 1 (mod 10), 6 ≡ 0 (mod 12)이고
            // -5 ≡ 0 (mod 10), -5 ≡ 1 (mod 12)이므로 6 × 천간 - 5 × 지지가 그 값이다.
            return Math.floorMod(6 * stem.ordinal - 5 * branch.ordinal, SEXAGENARY_SIZE)
        }

    override fun toString(): String = stem.korean + branch.korean

    companion object {
        const val SEXAGENARY_SIZE = 60

        /** 60갑자 순번으로 기둥을 만든다. 0은 갑자, 59는 계해이고, 범위를 넘으면 60으로 나눈 나머지를 쓴다. */
        fun ofSexagenary(index: Int): Pillar {
            val i = Math.floorMod(index, SEXAGENARY_SIZE)
            return Pillar(HeavenlyStem.of(i), EarthlyBranch.of(i))
        }

        /** "갑자"처럼 천간과 지지 두 글자로 된 기둥을 읽는다. */
        fun parse(text: String): Pillar {
            require(text.length == 2) { "기둥은 두 글자여야 합니다: $text" }
            return Pillar(HeavenlyStem.fromKorean(text.substring(0, 1)), EarthlyBranch.fromKorean(text.substring(1, 2)))
        }
    }
}
