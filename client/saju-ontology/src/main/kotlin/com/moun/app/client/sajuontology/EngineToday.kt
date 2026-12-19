package com.moun.app.client.sajuontology

import com.moun.app.client.sajuontology.json.EngineTodayReader
import java.time.LocalDate

/**
 * 오늘(`saju.today@1`)에서 제품이 읽는 칸. 칸이 null이면 엔진이 보류한 것이고 [onHold]에 까닭이 있다.
 *
 * @property raw 응답 원문(봉투 전체). 저장해 두었다가 [parse]로 다시 읽는다
 * @property materials LLM에 넘겨도 되는 재료. 출생값과 이름이 없다
 */
class EngineToday internal constructor(
    val raw: String,
    val version: EngineVersion,
    val iljin: Iljin?,
    val timeScores: TimeScores?,
    val luck: Luck?,
    val goodToCarry: GoodToCarry?,
    val missionKey: MissionKey?,
    val materials: List<Material>,
    val sentences: EngineSentences,
    val notices: List<EngineNotice>,
    val onHold: List<EngineOnHold>,
) {
    data class Iljin(
        val date: LocalDate?,
        val cheongan: IljinCharacter?,
        val jiji: IljinCharacter?,
    )

    /** @property effect `favorable`, `less-favorable` 등 */
    data class IljinCharacter(
        val character: EngineTerm,
        val ohaeng: EngineOhaeng?,
        val sipsin: EngineTerm?,
        val effect: String?,
    )

    /**
     * @property sijin 자시부터 열두 시진
     * @property dayParts 하루 다섯 구간
     */
    data class TimeScores(
        val dayBaseScore: Int?,
        val sijin: List<Sijin>,
        val dayParts: List<DayPart>,
    )

    data class Sijin(
        val jiji: EngineTerm?,
        val start: String?,
        val end: String?,
        val ohaeng: EngineOhaeng?,
        val score: Int?,
    )

    data class DayPart(
        val id: String,
        val sijin: List<EngineTerm>,
        val start: String?,
        val end: String?,
        val score: Int?,
    )

    /** @property direction `east`, `south`, `west`, `north`, `center` */
    data class Luck(
        val ohaeng: EngineOhaeng?,
        val direction: String?,
    )

    /** @property item 물건 ID(예: `notebook`) */
    data class GoodToCarry(
        val ohaeng: EngineOhaeng?,
        val item: String?,
    )

    /**
     * @property energy 미션을 고르는 기운. 갈리면 null이다
     * @property dayTendency 오늘의 결(`active`, `calm`)
     */
    data class MissionKey(
        val energy: EngineOhaeng?,
        val dayTendency: String?,
    )

    data class Material(
        val id: String,
        val effect: String?,
        val plainMeaning: String?,
        val reasons: List<String>,
        val sentence: String?,
    )

    companion object {
        /**
         * 저장한 원문을 다시 읽는다. 판 확인은 엔진을 부를 때 했으므로 여기서는 하지 않는다.
         *
         * @throws IllegalArgumentException 오늘의 봉투가 아닐 때
         */
        fun parse(raw: String): EngineToday = EngineTodayReader.read(raw)
    }
}
