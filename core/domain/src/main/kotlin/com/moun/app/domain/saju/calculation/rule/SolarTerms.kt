package com.moun.app.domain.saju.calculation.rule

import com.moun.app.domain.saju.calculation.ganji.EarthlyBranch
import com.tyme.solar.SolarTerm
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.ConcurrentHashMap

/**
 * 절(節) 12개의 순간. 연주는 입춘에, 월주는 절마다 바뀐다.
 *
 * 순간은 tyme4j로 구한다. 사주 엔진이 쓰는 tyme4ts와 같은 저자·버전이라 1900~2100년의 절 순간이 초까지 같다.
 * tyme4j의 팔자 기능은 쓰지 않고 절 순간만 받는다.
 */
object SolarTerms {

    /** 절 이름(tyme4j의 간체) → 그 절이 여는 달의 월지 */
    private val JIE: List<Pair<String, EarthlyBranch>> = listOf(
        "小寒" to EarthlyBranch.CHUK, "立春" to EarthlyBranch.IN, "惊蛰" to EarthlyBranch.MYO,
        "清明" to EarthlyBranch.JIN, "立夏" to EarthlyBranch.SA, "芒种" to EarthlyBranch.O,
        "小暑" to EarthlyBranch.MI, "立秋" to EarthlyBranch.SIN, "白露" to EarthlyBranch.YU,
        "寒露" to EarthlyBranch.SUL, "立冬" to EarthlyBranch.HAE, "大雪" to EarthlyBranch.JA,
    )

    /** tyme4j의 율리우스일은 UTC+8 기준이다 */
    private const val TYME_OFFSET_MILLIS = 8 * 3_600_000.0
    private const val UNIX_EPOCH_JULIAN_DAY = 2440587.5
    private const val MILLIS_PER_DAY = 86_400_000.0

    private val cache = ConcurrentHashMap<Int, List<Pair<Instant, EarthlyBranch>>>()

    /** 그해(양력) 절 12개의 순간과 월지. 순간 순이다 */
    fun of(year: Int): List<Pair<Instant, EarthlyBranch>> =
        cache.computeIfAbsent(year) { y -> JIE.map { (name, branch) -> instantOf(y, name) to branch } }

    /** 그해 입춘의 순간 */
    fun ipchun(year: Int): Instant = of(year).first { it.second == EarthlyBranch.IN }.first

    /** 사주의 해. 그해 입춘 전이면 앞 해다 */
    fun sajuYear(instant: Instant): Int {
        val year = instant.atOffset(ZoneOffset.UTC).year
        return if (instant < ipchun(year)) year - 1 else year
    }

    /** 순간이 속한 달의 월지. 순간 이하인 가장 늦은 절의 월지다 */
    fun monthBranch(instant: Instant): EarthlyBranch {
        val year = instant.atOffset(ZoneOffset.UTC).year
        return (of(year - 1) + of(year)).filter { it.first <= instant }.maxBy { it.first }.second
    }

    private fun instantOf(year: Int, name: String): Instant {
        val julianDay = SolarTerm.fromName(year, name).julianDay.day
        val seconds = Math.round(((julianDay - UNIX_EPOCH_JULIAN_DAY) * MILLIS_PER_DAY - TYME_OFFSET_MILLIS) / 1000.0)
        return Instant.ofEpochSecond(seconds)
    }
}
