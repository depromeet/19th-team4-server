package com.moun.app.api.fortune.dto

import com.moun.app.api.fortune.analysis.DailySajuAnalysis
import com.moun.app.api.fortune.service.DailyFortuneView
import com.moun.app.api.saju.engine.EngineFieldPath
import com.moun.app.api.saju.engine.dto.NoticeResponse
import com.moun.app.api.saju.engine.dto.OnHoldResponse
import com.moun.app.domain.saju.entity.ResultFormat
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate

/**
 * 오늘의 운세. 모양은 [resultFormat]이 정한다. 지금 설정이 아니라 운세를 만든 경로로 정해진다.
 * 엔진 운세에서 정해지지 않은 값은 null이고, null을 "없음"으로 그리지 않는다.
 */
data class DailyFortuneResponse(
    val fortuneDate: LocalDate,
    val dayPillar: String,
    @field:Schema(description = "LLM_V1 또는 ENGINE_V2. 엔진 전용 칸(timeFlow, iljin 등)이 이 값으로 정해진다")
    val resultFormat: ResultFormat,
    @field:Schema(
        description = "구간 이름과 점수의 맵. 서울 기준 새벽 00–06시, 아침 06–09시, 오전 09–12시, 낮 12–17시, 저녁 17–21시, 밤 21–24시이고 " +
            "이전에 저장된 LLM_V1 운세는 당시 구간이다. ENGINE_V2는 시진 점수를 겹친 시간만큼 평균한 값이고 정하지 못한 구간은 null이다",
    )
    val timeScores: Map<String, Int?>,
    @field:Schema(description = "시진 열둘과 구간 다섯. ENGINE_V2에만 있다", nullable = true)
    val timeFlow: EngineTimeScores?,
    @field:Schema(description = "한 줄 운세. ENGINE_V2는 엔진 문장이고 초고면 null", nullable = true)
    val headline: String?,
    val adviceTitle: String,
    val adviceBody: String,
    val goodPoint: String,
    val cautionPoint: String,
    @field:Schema(description = "ENGINE_V2는 엔진 문장이고 초고면 null", nullable = true)
    val luckyItem: String?,
    @field:Schema(description = "ENGINE_V2는 엔진 문장이고 초고면 null", nullable = true)
    val luckyColor: String?,
    @field:Schema(description = "ENGINE_V2는 엔진 문장이고 초고면 null", nullable = true)
    val luckyDirection: String?,
    @field:Schema(description = "일진 두 글자. ENGINE_V2에만 있다", nullable = true)
    val iljin: EngineIljin?,
    @field:Schema(description = "행운의 기운과 방위. ENGINE_V2에만 있다", nullable = true)
    val luck: EngineLuck?,
    @field:Schema(description = "지니면 좋은 것. ENGINE_V2에만 있다", nullable = true)
    val goodToCarry: EngineGoodToCarry?,
    @field:Schema(description = "ENGINE_V2에만 있다", nullable = true)
    val notices: List<NoticeResponse>?,
    @field:Schema(description = "정해지지 않은 칸. ENGINE_V2에만 있다", nullable = true)
    val onHold: List<OnHoldResponse>?,
) {
    companion object {
        fun from(fortune: DailyFortuneView): DailyFortuneResponse = DailyFortuneResponse(
            fortuneDate = fortune.fortuneDate,
            dayPillar = fortune.dayPillar.toString(),
            resultFormat = fortune.resultFormat,
            timeScores = fortune.timeScores,
            timeFlow = fortune.analysis?.let { EngineTimeScores.from(it.timeFlow) },
            headline = fortune.summary,
            adviceTitle = fortune.text.adviceTitle,
            adviceBody = fortune.text.adviceBody,
            goodPoint = fortune.text.goodPoint,
            cautionPoint = fortune.text.cautionPoint,
            luckyItem = fortune.text.luckyItem,
            luckyColor = fortune.text.luckyColor,
            luckyDirection = fortune.text.luckyDirection,
            iljin = fortune.analysis?.dayPillar?.let(EngineIljin::from),
            luck = fortune.analysis?.luck?.let(EngineLuck::from),
            goodToCarry = fortune.analysis?.goodToCarry?.let(EngineGoodToCarry::from),
            notices = fortune.analysis?.notices?.map(::notice),
            onHold = fortune.analysis?.onHold?.map(::onHold),
        )

        /** 알림이 걸린 칸 경로는 응답 이름(API 경로)으로 바꾼다 */
        private fun notice(notice: DailySajuAnalysis.Notice) = NoticeResponse(
            id = notice.id,
            fields = notice.fields.map(EngineFieldPath::toApi),
            sentenceKeys = notice.sentenceKeys,
            screenTextKeys = notice.screenTextKeys,
        )

        private fun onHold(onHold: DailySajuAnalysis.OnHold) =
            OnHoldResponse(EngineFieldPath.toApi(onHold.field), onHold.reasons, onHold.partial)
    }
}
