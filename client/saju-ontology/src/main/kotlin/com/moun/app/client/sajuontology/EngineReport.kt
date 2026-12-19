package com.moun.app.client.sajuontology

import com.moun.app.client.sajuontology.json.EngineReportReader

/**
 * 결과 리포트(`saju.report@2`)에서 제품이 읽는 칸.
 *
 * 칸이 null이면 엔진이 보류한 것이고 [onHold]에 까닭이 있다. 달 묶음의 "없음"은 null이 아니라 빈 [Months]다.
 *
 * @property raw 응답 원문(봉투 전체). 저장해 두었다가 [parse]로 다시 읽는다
 */
class EngineReport internal constructor(
    val raw: String,
    val version: EngineVersion,
    val hero: Hero?,
    val cornerstone: EngineOhaeng?,
    val lastYear: ReportYear?,
    val thisYear: ReportYear?,
    val innateSelf: InnateSelf?,
    val concern: Concern?,
    val lackingEnergy: LackingEnergy?,
    val sentences: EngineSentences,
    val recommendedWishes: List<RecommendedWish>,
    val notices: List<EngineNotice>,
    val onHold: List<EngineOnHold>,
) {
    /**
     * @property flowScore 볼 해의 흐름 점수(50–100)
     * @property goodMonth 기준을 넘는 달. null이면 보류다
     * @property gemstone 원석. null이면 보류다
     * @property energyToFill 채울 기운
     * @property concernTiming 고민 분야의 때. null이면 보류다
     */
    data class Hero(
        val flowScore: Int?,
        val goodMonth: Months?,
        val gemstone: Gemstone?,
        val energyToFill: EngineOhaeng?,
        val concernTiming: ConcernTiming? = null,
    )

    /**
     * 고민 분야의 때(예: 취업운이 열리는 때 11–12월). 때가 없는 해는 [kind]가 null이고 달이 비어 있다.
     *
     * @property kind `opening`(열리는 때), `cautious`(신중한 때) 또는 null
     * @property label 분야와 때 형태에 따라 엔진이 정한 이름. 때가 없으면 그 해를 이르는 말이다
     */
    data class ConcernTiming(
        val kind: String?,
        val label: String?,
        val months: Months,
    )

    /**
     * @property derivedFrom 원석을 정한 근거(`gyeoksin` 또는 `ilgan`)
     * @property sipsin 십신 ID의 끝 낱말. 일간으로 정했으면 null
     */
    data class Gemstone(
        val derivedFrom: String?,
        val sipsin: String?,
        val ilgan: String?,
        val ohaeng: EngineOhaeng?,
    )

    /**
     * 달 묶음. 달이 비어 있으면 엔진이 "없음"이라고 판단한 것이다.
     *
     * @property representativeMonth 달이 여럿일 때 대표 달
     */
    data class Months(
        val months: List<Int>,
        val representativeMonth: Int?,
    )

    /**
     * @property monthBars 1월부터 열두 달 막대
     * @property lowMonth 기준 아래로 내려간 달
     * @property heavyPeriod 가장 무거웠던 시기(지난해만)
     * @property respitePeriod 그나마 숨 쉰 시기(지난해만)
     * @property halves 상반기와 하반기(볼 해만)
     * @property seunStemOhaeng 그해 천간의 오행
     */
    data class ReportYear(
        val year: Int?,
        val monthBars: List<MonthBar>,
        val lowMonth: Months?,
        val heavyPeriod: Months?,
        val respitePeriod: Months?,
        val halves: List<Half>,
        val seunStemOhaeng: EngineOhaeng?,
    )

    /** @property barHeight 0–100이고 50이 가운데다 */
    data class MonthBar(
        val month: Int,
        val barHeight: Int?,
    )

    /**
     * @property half `sang` 또는 `ha`
     * @property kind 반기의 결. label을 화면에 쓴다
     */
    data class Half(
        val half: String,
        val average: Double?,
        val kind: EngineTerm?,
    )

    /** @property dispositions 엔진 차례대로 많아야 셋 */
    data class InnateSelf(
        val dispositions: List<Disposition>,
    )

    /**
     * @property sipsin 십신 ID의 끝 낱말(예: `sanggwan`)
     * @property line `strength` 또는 `weakness`
     */
    data class Disposition(
        val sipsin: String?,
        val line: String?,
    )

    /**
     * @property id 분야 엔진 값(예: `career`)
     * @property periods 1분기부터 넷. 보류된 분기는 null이다
     * @property goodFor 서비스 기준 옵션을 켰을 때만 온다
     * @property carefulWith 서비스 기준 옵션을 켰을 때만 온다
     */
    data class Concern(
        val id: String,
        val periods: List<Period?>,
        val goodFor: List<KeyedSentence>?,
        val carefulWith: List<KeyedSentence>?,
    )

    /**
     * @property label 분기 형태. 끝 낱말이 문장의 `selected_by.periods`와 맞는다
     * @property average 세 달 막대의 평균
     */
    data class Period(
        val quarter: Int,
        val months: List<Int>,
        val label: EngineTerm?,
        val highlighted: Boolean,
        val average: Double?,
    )

    data class KeyedSentence(
        val displayOrder: Int,
        val key: String,
    )

    /** @property distribution 오행마다 글자 수. 응답 차례를 지킨다 */
    data class LackingEnergy(
        val distribution: List<OhaengCount>,
    )

    data class OhaengCount(
        val ohaeng: EngineOhaeng?,
        val count: Int?,
    )

    /**
     * @property key 글을 찾는 문장 키
     * @property source `saju` 또는 분야 공통 소원이면 `concern-wide`
     */
    data class RecommendedWish(
        val displayOrder: Int,
        val field: String?,
        val key: String,
        val source: String?,
    )

    companion object {
        /**
         * 저장한 원문을 다시 읽는다. 판 확인은 엔진을 부를 때 했으므로 여기서는 하지 않는다.
         *
         * @throws IllegalArgumentException 결과 리포트의 봉투가 아닐 때
         */
        fun parse(raw: String): EngineReport = EngineReportReader.read(raw)
    }
}
