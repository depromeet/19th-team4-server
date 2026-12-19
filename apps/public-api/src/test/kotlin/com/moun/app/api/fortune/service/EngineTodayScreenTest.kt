package com.moun.app.api.fortune.service

import com.moun.app.client.sajuontology.EngineToday
import com.moun.app.client.sajuontology.FakeEngine
import org.junit.jupiter.api.Test
import tools.jackson.databind.node.ObjectNode
import kotlin.test.assertEquals

class EngineTodayScreenTest {

    @Test
    fun `시진 점수를 구간과 겹친 분만큼 평균해 여섯 구간을 만든다`() {
        // 子 83, 丑 73, 寅 83, 卯 83, 辰부터 戌까지 73, 亥 83
        val scores = listOf(83, 73, 83, 83, 73, 73, 73, 73, 73, 73, 73, 83)

        val parts = EngineTodayScreen.sixParts(today(scores))

        assertEquals(mapOf("새벽" to 80, "아침" to 78, "오전" to 73, "낮" to 73, "저녁" to 73, "밤" to 81), parts)
    }

    @Test
    fun `겹치는 시진 점수가 하나라도 없으면 그 구간은 null이다`() {
        // 午(11:30–13:30)는 오전과 낮에 걸친다
        val scores = listOf(83, 73, 83, 83, 73, 73, null, 73, 73, 73, 73, 83)

        val parts = EngineTodayScreen.sixParts(today(scores))

        assertEquals(null, parts["오전"])
        assertEquals(null, parts["낮"])
        assertEquals(80, parts["새벽"])
        assertEquals(73, parts["저녁"])
    }

    private fun today(scores: List<Int?>): EngineToday {
        val example = FakeEngine.example("saju-today.json")
        val sijin = example["response"]["results"]["time_scores"]["sijin"]
        scores.forEachIndexed { i, score ->
            val row = sijin[i] as ObjectNode
            if (score == null) row.putNull("score") else row.put("score", score)
        }
        return EngineToday.parse(FakeEngine.mapper.writeValueAsString(example["response"]))
    }
}
