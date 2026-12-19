package com.moun.app.api.fortune.service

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
}
