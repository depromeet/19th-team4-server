package com.moun.app.api.saju.engine

/**
 * 엔진 칸 경로(점으로 이은 snake_case)를 API 칸 경로로 바꾼다.
 *
 * 보류·알림의 경로가 응답 DTO 이름과 어긋나지 않도록 이름 바꾸기는 이 함수 하나가 맡는다.
 * 대부분은 camelCase로만 바꾸고, 응답에서 이름을 바꾼 칸(오행 → element 등)만 표로 바꾼다.
 */
object EngineFieldPath {
    private val ANYWHERE = mapOf(
        // 엔진 시간대 점수는 응답에서 timeFlow로 싣는다. timeScores는 여섯 구간 맵이다
        "time_scores" to "timeFlow",
        "ohaeng" to "element",
        "cheongan" to "stem",
        "jiji" to "branch",
    )

    fun toApi(path: String): String = path.split('.').joinToString(".") { segment -> ANYWHERE[segment] ?: camel(segment) }

    private fun camel(segment: String): String =
        segment.split('_').filter { it.isNotEmpty() }.mapIndexed { i, part ->
            if (i == 0) part else part.replaceFirstChar(Char::uppercaseChar)
        }.joinToString("").ifEmpty { segment }
}
