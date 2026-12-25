package com.moun.app.api.fortune.service

import com.moun.app.api.fortune.dto.EngineDayPart
import com.moun.app.api.fortune.dto.EngineGoodToCarry
import com.moun.app.api.fortune.dto.EngineIljin
import com.moun.app.api.fortune.dto.EngineIljinCharacter
import com.moun.app.api.fortune.dto.EngineLuck
import com.moun.app.api.fortune.dto.EngineSijinScore
import com.moun.app.api.fortune.dto.EngineTimeScores
import com.moun.app.api.saju.engine.EngineFieldPath
import com.moun.app.api.saju.engine.EngineVocabulary
import com.moun.app.api.saju.engine.dto.NoticeResponse
import com.moun.app.api.saju.engine.dto.OnHoldResponse
import com.moun.app.client.sajuontology.EngineToday
import kotlin.math.roundToInt

/**
 * 저장한 오늘 원문에서 응답 칸을 다시 만든다. 엔진 이름을 응답 이름(camelCase, 오행 → element)으로 바꾸는 일도 여기서 한다.
 */
object EngineTodayScreen {

    /**
     * 시진 점수로 화면의 여섯 구간(서울 기준 새벽 0–6시, 아침 6–9시, 오전 9–12시, 낮 12–17시, 저녁 17–21시, 밤 21–24시)을 만든다.
     * 시진 경계는 구간 경계와 30분 어긋나므로 구간과 겹친 분만큼 가중 평균해 반올림한다.
     * 겹치는 시진 가운데 하나라도 점수가 없으면 그 구간은 null이다.
     */
    fun sixParts(today: EngineToday): Map<String, Int?> {
        val spans = today.timeScores?.sijin.orEmpty().flatMap { sijin ->
            val start = minutes(sijin.start) ?: return@flatMap emptyList()
            val end = minutes(sijin.end) ?: return@flatMap emptyList()
            // 자시는 23:30에 시작해 다음 날 01:30에 끝난다
            val ranges = if (end > start) listOf(start until end) else listOf(start until DAY, 0 until end)
            ranges.map { it to sijin.score }
        }
        return SIX_PARTS.associate { (name, part) ->
            val overlaps = spans.mapNotNull { (range, score) ->
                val minutes = minOf(range.last, part.last) - maxOf(range.first, part.first) + 1
                if (minutes > 0) minutes to score else null
            }
            val score = if (overlaps.isEmpty() || overlaps.any { it.second == null }) {
                null
            } else {
                (overlaps.sumOf { (minutes, score) -> minutes * score!! }.toDouble() / overlaps.sumOf { it.first }).roundToInt()
            }
            name to score
        }
    }

    fun timeFlow(today: EngineToday): EngineTimeScores {
        val scores = today.timeScores
        return EngineTimeScores(
            dayBaseScore = scores?.dayBaseScore,
            sijin = scores?.sijin.orEmpty().map { sijin ->
                EngineSijinScore(
                    branch = sijin.jiji?.let(EngineVocabulary::term),
                    start = sijin.start,
                    end = sijin.end,
                    element = EngineVocabulary.element(sijin.ohaeng),
                    score = sijin.score,
                )
            },
            dayParts = scores?.dayParts.orEmpty().map { part ->
                EngineDayPart(part.id, part.sijin.map(EngineVocabulary::term), part.start, part.end, part.score)
            },
        )
    }

    fun view(today: EngineToday): EngineTodayView = EngineTodayView(
        timeFlow = timeFlow(today),
        iljin = today.iljin?.let { iljin -> EngineIljin(iljin.cheongan?.let(::character), iljin.jiji?.let(::character)) },
        luck = today.luck?.let { EngineLuck(EngineVocabulary.element(it.ohaeng), it.direction) },
        goodToCarry = today.goodToCarry?.let { EngineGoodToCarry(EngineVocabulary.element(it.ohaeng), it.item) },
        notices = today.notices.map { notice ->
            NoticeResponse(notice.id, notice.fields.map(EngineFieldPath::toApi), notice.sentences, notice.screenTextKeys)
        },
        onHold = today.onHold.map { OnHoldResponse(EngineFieldPath.toApi(it.field), it.reasons, it.partial) },
        materials = today.materials,
        dayTendency = today.missionKey?.dayTendency,
    )

    private const val DAY = 24 * 60

    private val SIX_PARTS = listOf(
        "새벽" to (0 until 6 * 60),
        "아침" to (6 * 60 until 9 * 60),
        "오전" to (9 * 60 until 12 * 60),
        "낮" to (12 * 60 until 17 * 60),
        "저녁" to (17 * 60 until 21 * 60),
        "밤" to (21 * 60 until DAY),
    )

    /** "HH:mm"을 0시부터의 분으로 */
    private fun minutes(time: String?): Int? {
        val (hour, minute) = time?.split(':')?.takeIf { it.size == 2 }?.map { it.toIntOrNull() ?: return null } ?: return null
        return (hour * 60 + minute).takeIf { it in 0 until DAY }
    }

    private fun character(character: EngineToday.IljinCharacter) = EngineIljinCharacter(
        character = EngineVocabulary.term(character.character),
        element = EngineVocabulary.element(character.ohaeng),
        sipsin = character.sipsin?.let(EngineVocabulary::term),
        effect = character.effect,
    )
}
