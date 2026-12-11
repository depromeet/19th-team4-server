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
 * 날짜는 절입일에서 하루 이상 떨어뜨렸고, 시각은 30분 보정을 하든 안 하든 같은 시진이 되도록 시진 경계에서 떨어뜨렸다.
 * 23시대 출생은 자시 규칙(`JasiRule`, 기준 시각 23시 환일)대로 다음 날 일주와 자시로 적었다.
 * 서머타임·옛 표준시 시기 출생은 넣지 않았다. 이 시기는 `JasiRuleTest`와 `PillarValidatorTest`의 엔진 검증 값으로 확인한다.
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

    /** 0시~1시 출생 */
    JASI,

    /** 출생 시각 모름 */
    NO_TIME,
}
