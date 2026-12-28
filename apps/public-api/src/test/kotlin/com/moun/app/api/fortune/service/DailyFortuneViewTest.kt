package com.moun.app.api.fortune.service

import com.moun.app.api.fortune.analysis.DailySajuAnalysis
import com.moun.app.domain.saju.calculation.ganji.Pillar
import com.moun.app.domain.saju.calculation.port.DailyFortuneText
import com.moun.app.domain.saju.entity.ResultFormat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import kotlin.test.assertEquals

class DailyFortuneViewTest {

    @Test
    fun `LLM 운세의 개운법 설명 재료는 예전 프롬프트 줄과 같다`() {
        val view = DailyFortuneView(
            fortuneDate = LocalDate.of(2027, 1, 15),
            dayPillar = Pillar.parse("갑자"),
            resultFormat = ResultFormat.LLM_V1,
            timeScores = linkedMapOf("아침" to 70, "낮" to 80),
            text = DailyFortuneText("준비한 만큼 돌아오는 날", "제목", "본문", "좋은 점", "조심할 점", "손목시계", "연두", "동쪽"),
        )

        assertEquals(
            "일진: ${view.dayPillar}\n시간대별 점수: {아침=70, 낮=80}\n운세 요약: 준비한 만큼 돌아오는 날",
            view.explanationMaterial(),
        )
    }

    @Test
    fun `엔진 운세의 개운법 설명 재료는 엔진이 고른 재료의 뜻과 까닭만 한 줄씩 적는다`() {
        val view = DailyFortuneView(
            fortuneDate = LocalDate.of(2027, 1, 15),
            dayPillar = Pillar.parse("갑자"),
            resultFormat = ResultFormat.ENGINE_V2,
            timeScores = linkedMapOf("아침" to 70, "낮" to null),
            text = DailyFortuneText("요약", "제목", "본문", "좋은 점", "조심할 점", "수첩", "검은색", "북쪽"),
            analysis = DailySajuAnalysis(
                materials = listOf(
                    DailySajuAnalysis.WritingMaterial("iljin.cheongan", "favorable", "남다르게 보는 기운이에요", listOf("오늘 글자가 좋게 작용해요", "직장 일에도 좋아요")),
                    DailySajuAnalysis.WritingMaterial("day-energy", reasons = listOf("물 기운을 그대로 써요")),
                    DailySajuAnalysis.WritingMaterial("headline", sentence = "집중하기 좋아요"),
                ),
            ),
        )

        assertEquals(
            """
            오늘의 운세:
              iljin.cheongan: 남다르게 보는 기운이에요: 오늘 글자가 좋게 작용해요 / 직장 일에도 좋아요
              day-energy: 물 기운을 그대로 써요
              headline
            """.trimIndent(),
            view.explanationMaterial(),
        )
    }
}
