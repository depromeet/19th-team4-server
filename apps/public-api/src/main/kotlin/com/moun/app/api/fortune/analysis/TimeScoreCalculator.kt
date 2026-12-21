package com.moun.app.api.fortune.analysis

import kotlin.math.roundToInt

/**
 * 화면의 시간대별 점수. 시진 점수로 여섯 구간(서울 기준 새벽 0–6시, 아침 6–9시, 오전 9–12시, 낮 12–17시, 저녁 17–21시, 밤 21–24시)을 만든다.
 * 시진 경계는 구간 경계와 30분 어긋나므로 구간과 겹친 분만큼 가중 평균해 반올림한다.
 * 겹치는 시진 가운데 하나라도 점수가 없으면 그 구간은 null이다.
 *
 * 저장하지 않고 읽을 때마다 센다. JSON 칸에 맵으로 넣으면 키 차례가 바뀌어 응답이 달라진다.
 */
object TimeScoreCalculator {
    /** 구간 이름과 점수. 차례는 새벽부터 밤까지다 */
    fun calculate(timeFlow: DailySajuAnalysis.TimeFlow?): Map<String, Int?> {
        val spans = timeFlow?.sijin.orEmpty().flatMap { sijin ->
            val start = minutes(sijin.start) ?: return@flatMap emptyList()
            val end = minutes(sijin.end) ?: return@flatMap emptyList()
            // 자시는 23:30에 시작해 다음 날 01:30에 끝난다
            val ranges = if (end > start) listOf(start until end) else listOf(start until DAY, 0 until end)
            ranges.map { it to sijin.score }
        }
        return PARTS.associate { (name, part) -> name to average(spans, part) }
    }

    /** 구간과 겹친 시진 점수를 겹친 분만큼 가중 평균한다. 겹친 시진이 없거나 그 가운데 하나라도 점수가 없으면 null이다 */
    private fun average(spans: List<Pair<IntRange, Int?>>, part: IntRange): Int? {
        val overlaps = spans.mapNotNull { (range, score) ->
            val minutes = minOf(range.last, part.last) - maxOf(range.first, part.first) + 1
            if (minutes > 0) minutes to score else null
        }
        if (overlaps.isEmpty()) return null
        val weightedSum = overlaps.sumOf { (minutes, score) -> minutes * (score ?: return null) }
        return (weightedSum.toDouble() / overlaps.sumOf { it.first }).roundToInt()
    }

    private const val DAY = 24 * 60

    private val PARTS = listOf(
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
}
