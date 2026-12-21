package com.moun.app.api.fortune.analysis

import com.fasterxml.jackson.annotation.JsonIgnore
import com.moun.app.api.saju.engine.EngineVocabulary
import com.moun.app.client.sajuontology.EngineTerm
import com.moun.app.client.sajuontology.EngineToday
import com.moun.app.domain.saju.calculation.ganji.FiveElement

/**
 * 그날의 사주 분석. 엔진의 오늘([EngineToday]) 가운데 서버가 쓰는 값만 서버 낱말로 옮긴 것이고, 엔진 운세(ENGINE_V2)에만 있다.
 *
 * 운세를 만들 때 한 번 옮기고, 저장하는 모양도 이 값이다. 그래서 필드는 빼거나 뜻을 바꾸지 않고 더하기만 한다.
 * 필드는 모두 null 허용이거나 기본값이 있어, 필드를 더해도 그 앞에 저장한 행이 읽힌다.
 * 닫힌 어휘(오행)는 서버 enum으로 옮기고, 열린 어휘(`effect`, `direction`, `item`, `dayTendency`)는 글자 그대로 둔다.
 * 보류와 알림의 칸 경로는 엔진 경로 그대로 두고, 응답에서 API 경로로 바꾼다.
 *
 * @property version 운세를 만든 엔진 판
 * @property dayPillar 일진 두 글자
 * @property timeFlow 시진 열둘과 구간 다섯
 * @property materials 엔진이 LLM에 넘겨도 된다고 고른 재료. 출생값과 이름이 없다
 */
data class DailySajuAnalysis(
    val version: Version? = null,
    val dayPillar: DayPillar? = null,
    val timeFlow: TimeFlow? = null,
    val luck: Luck? = null,
    val goodToCarry: GoodToCarry? = null,
    val missionKey: MissionKey? = null,
    val notices: List<Notice> = emptyList(),
    val onHold: List<OnHold> = emptyList(),
    val materials: List<WritingMaterial> = emptyList(),
) {
    /** 오늘의 결(`active`, `calm`). 미션 열쇠에서 바로 읽는다 */
    @get:JsonIgnore
    val dayTendency: String? get() = missionKey?.dayTendency

    /**
     * @property question 실행한 질문 유형과 전체 버전(예: `saju.today@1.1.0`)
     * @property wongukFormat `four-pillars` 또는 시각을 모를 때 `three-pillars`
     */
    data class Version(
        val question: String? = null,
        val knowledgeBaseVersion: String? = null,
        val structureHash: String? = null,
        val assetHash: String? = null,
        val wongukFormat: String? = null,
    )

    data class DayPillar(
        val stem: PillarCharacter? = null,
        val branch: PillarCharacter? = null,
    )

    /**
     * 천간이나 지지 한 글자
     *
     * @property effect `favorable`, `less-favorable` 등
     */
    data class PillarCharacter(
        val character: Term? = null,
        val element: FiveElement? = null,
        val sipsin: Term? = null,
        val effect: String? = null,
    )

    /** 엔진 어휘 값. 판단은 [id]로 하고 [label]은 보여 주기만 한다 */
    data class Term(
        val id: String = "",
        val label: String = "",
    )

    /**
     * @property sijin 자시부터 열두 시진
     * @property dayParts 하루 다섯 구간(시진 경계)
     */
    data class TimeFlow(
        val dayBaseScore: Int? = null,
        val sijin: List<SijinScore> = emptyList(),
        val dayParts: List<DayPartScore> = emptyList(),
    )

    /** @property start `HH:mm`. 자시는 23:30에 시작해 다음 날 01:30에 끝난다 */
    data class SijinScore(
        val branch: Term? = null,
        val start: String? = null,
        val end: String? = null,
        val element: FiveElement? = null,
        val score: Int? = null,
    )

    /** @property id `dawn`, `morning`, `daytime`, `evening`, `night` */
    data class DayPartScore(
        val id: String = "",
        val sijin: List<Term> = emptyList(),
        val start: String? = null,
        val end: String? = null,
        val score: Int? = null,
    )

    /** @property direction 방위 ID(`east`, `south`, `west`, `north`, `center`) */
    data class Luck(
        val element: FiveElement? = null,
        val direction: String? = null,
    )

    /** @property item 물건 ID(예: `notebook`) */
    data class GoodToCarry(
        val element: FiveElement? = null,
        val item: String? = null,
    )

    /**
     * @property energy 미션을 고르는 기운. 갈리면 null이다
     * @property dayTendency 오늘의 결(`active`, `calm`)
     */
    data class MissionKey(
        val energy: FiveElement? = null,
        val dayTendency: String? = null,
    )

    /**
     * @property fields 알림이 걸린 엔진 칸 경로
     * @property sentenceKeys 알림 글의 문장 키
     * @property screenTextKeys 제품이 가진 화면 글의 키
     */
    data class Notice(
        val id: String = "",
        val fields: List<String> = emptyList(),
        val sentenceKeys: List<String> = emptyList(),
        val screenTextKeys: List<String> = emptyList(),
    )

    /**
     * 정해지지 않은 칸. 그 칸은 null이고 "없음"과 다르다.
     *
     * @property field 엔진 칸 경로
     * @property partial 참이면 칸의 일부만 보류했고 나머지는 값이 있다
     */
    data class OnHold(
        val field: String = "",
        val reasons: List<String> = emptyList(),
        val partial: Boolean = false,
    )

    data class WritingMaterial(
        val id: String = "",
        val effect: String? = null,
        val plainMeaning: String? = null,
        val reasons: List<String> = emptyList(),
        val sentence: String? = null,
    )

    companion object {
        /** 엔진의 오늘에서 서버가 쓰는 것만 옮긴다. 오행은 서버 enum으로 옮기고 칸 경로는 그대로 둔다 */
        fun from(today: EngineToday): DailySajuAnalysis = DailySajuAnalysis(
            version = today.version.let { version ->
                Version(
                    question = version.question,
                    knowledgeBaseVersion = version.knowledgeBaseVersion,
                    structureHash = version.structureHash,
                    assetHash = version.assetHash,
                    wongukFormat = version.wongukFormat,
                )
            },
            dayPillar = today.iljin?.let { DayPillar(it.cheongan?.let(::pillarCharacter), it.jiji?.let(::pillarCharacter)) },
            timeFlow = today.timeScores?.let { scores ->
                TimeFlow(
                    dayBaseScore = scores.dayBaseScore,
                    sijin = scores.sijin.map { sijin ->
                        SijinScore(
                            branch = sijin.jiji?.let(::term),
                            start = sijin.start,
                            end = sijin.end,
                            element = EngineVocabulary.element(sijin.ohaeng),
                            score = sijin.score,
                        )
                    },
                    dayParts = scores.dayParts.map { part ->
                        DayPartScore(
                            id = part.id,
                            sijin = part.sijin.map(::term),
                            start = part.start,
                            end = part.end,
                            score = part.score,
                        )
                    },
                )
            },
            luck = today.luck?.let { Luck(EngineVocabulary.element(it.ohaeng), it.direction) },
            goodToCarry = today.goodToCarry?.let { GoodToCarry(EngineVocabulary.element(it.ohaeng), it.item) },
            missionKey = today.missionKey?.let { MissionKey(EngineVocabulary.element(it.energy), it.dayTendency) },
            notices = today.notices.map {
                Notice(
                    id = it.id,
                    fields = it.fields,
                    sentenceKeys = it.sentences,
                    screenTextKeys = it.screenTextKeys,
                )
            },
            onHold = today.onHold.map { OnHold(it.field, it.reasons, it.partial) },
            materials = today.materials.map {
                WritingMaterial(
                    id = it.id,
                    effect = it.effect,
                    plainMeaning = it.plainMeaning,
                    reasons = it.reasons,
                    sentence = it.sentence,
                )
            },
        )

        private fun term(term: EngineTerm) = Term(term.id, term.label)

        private fun pillarCharacter(source: EngineToday.IljinCharacter) = PillarCharacter(
            character = term(source.character),
            element = EngineVocabulary.element(source.ohaeng),
            sipsin = source.sipsin?.let(::term),
            effect = source.effect,
        )
    }
}
