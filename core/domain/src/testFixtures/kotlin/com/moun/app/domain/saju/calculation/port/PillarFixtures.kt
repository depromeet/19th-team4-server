package com.moun.app.domain.saju.calculation.port

import com.moun.app.domain.saju.calculation.ganji.BirthInput
import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.ganji.Pillar
import java.time.LocalDate
import java.time.LocalTime

/**
 * 사주팔자 표본. 생년월일·시각과 만세력 기준의 기대 기둥이다.
 *
 * 구현이 바뀌어도 같은 표본을 맞혀야 한다. 출시 전에 LLM 구현의 정확도를 잴 때도 쓴다.
 *
 * 기준은 사주 엔진이다. 연주·월주는 절입 순간, 일주·시주는 기준 시각(UTC+8:30)의 23시 환일로 정한다.
 * [PillarFixtureTag.ENGINE] 표본은 엔진이 낸 검증 값 그대로이고, 절입 순간이나 자시·서머타임 경계 바로 옆 출생도 있다.
 * 나머지 표본은 날짜를 절입일에서 하루 이상, 시각을 시진 경계에서 떨어뜨려 골랐다.
 */
object PillarFixtures {

    val all: List<PillarFixture> by lazy { load() }

    private fun load(): List<PillarFixture> {
        val stream = requireNotNull(PillarFixtures::class.java.getResourceAsStream("/saju/calculation/pillar-fixtures.csv")) {
            "pillar-fixtures.csv가 없습니다"
        }
        return stream.bufferedReader().useLines { lines ->
            lines.drop(1).filter { it.isNotBlank() }.map(::parse).toList()
        }
    }

    private fun parse(line: String): PillarFixture {
        val c = line.split(",")
        require(c.size == 8) { "열이 8개여야 합니다: $line" }
        return PillarFixture(
            name = c[0],
            input = BirthInput(LocalDate.parse(c[1]), c[2].ifBlank { null }?.let(LocalTime::parse)),
            expected = FourPillars(
                year = Pillar.parse(c[3]),
                month = Pillar.parse(c[4]),
                day = Pillar.parse(c[5]),
                hour = c[6].ifBlank { null }?.let(Pillar::parse),
            ),
            tags = c[7].split("|").map(PillarFixtureTag::valueOf).toSet(),
        )
    }
}

data class PillarFixture(
    val name: String,
    val input: BirthInput,
    val expected: FourPillars,
    val tags: Set<PillarFixtureTag>,
)

enum class PillarFixtureTag {
    /** 경계에서 떨어진 날짜 */
    GENERAL,

    /** 입춘 무렵이거나 1월이라 연주가 앞 해인지 확인 */
    IPCHUN,

    /** 절입일 앞뒤라 월지가 바뀌는지 확인 */
    JEOLGI,

    /** 자시 경계 근처 출생(23시대~1시대) */
    JASI,

    /** 출생 시각 모름 */
    NO_TIME,

    /** 서머타임이나 옛 표준시(UTC+8:30) 시기라 시계와 기준 시각의 차이가 30분이 아님 */
    DST,

    /** 사주 엔진의 검증 값. 절입 순간, 자시·서머타임 경계 바로 옆 출생도 있다 */
    ENGINE,
}
