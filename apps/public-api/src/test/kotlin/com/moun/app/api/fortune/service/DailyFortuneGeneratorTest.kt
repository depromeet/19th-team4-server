package com.moun.app.api.fortune.service

import com.moun.app.api.fortune.writer.DailyFortuneDraft
import com.moun.app.api.fortune.writer.DailyFortunePrompt
import com.moun.app.api.fortune.writer.DailyFortuneWriter
import com.moun.app.api.saju.calculation.llm.FakeLlmClient
import com.moun.app.api.saju.engine.EngineResultException
import com.moun.app.client.sajuontology.EngineToday
import com.moun.app.client.sajuontology.FakeEngine
import com.moun.app.client.sajuontology.FakeSajuEngineClient
import com.moun.app.client.sajuontology.error.EngineUnavailableException
import com.moun.app.domain.saju.calculation.ganji.Pillar
import com.moun.app.domain.saju.input.BirthDate
import com.moun.app.domain.saju.input.CalendarType
import com.moun.app.domain.saju.input.ConcernCategory
import com.moun.app.domain.saju.input.Gender
import com.moun.app.domain.saju.input.SajuInput
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import tools.jackson.databind.node.ObjectNode
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class DailyFortuneGeneratorTest {
    private val input = SajuInput("김하늘", Gender.FEMALE, BirthDate(1979, 12, 23), CalendarType.SOLAR, false, LocalTime.of(12, 35))

    @Test
    fun `오늘의 운세는 엔진 값과 재료로 쓴 LLM 조언을 합친다`() {
        val client = FakeSajuEngineClient(onToday = { EngineToday.parse(FakeEngine.response("saju-today.json")) })
        val llm = FakeLlmClient(DailyFortuneDraft(" 집중의 날 ", "오늘은 한 가지 일에 오래 머물러 보세요.", "깊이 몰입할 수 있어요", "약속을 몰아 잡지 마세요"))

        val fortune = DailyFortuneGenerator(client, DailyFortuneWriter(llm))
            .generate(input, ConcernCategory.CAREER, LocalDate.of(2027, 3, 5), Duration.ofSeconds(15))

        assertEquals(Pillar.parse("계미"), fortune.dayPillar)
        assertEquals("방해받지 않고 나만의 작업에 집중하기 좋아요", fortune.headline)
        // 행운 색과 지니면 좋은 것은 지니면 좋은 것 문장, 행운 방향은 방위 이름이다
        assertEquals("검은색", fortune.luckyColor)
        assertEquals("수첩", fortune.luckyItem)
        assertEquals("북쪽", fortune.luckyDirection)
        assertEquals("집중의 날", fortune.generatedText.adviceTitle)
        assertEquals("engine:saju.today@1.1.0", fortune.calculationEngine)
        assertEquals("career", client.todays.single().concernField)
        val prompt = llm.requests.single()
        assertEquals(DailyFortunePrompt.PURPOSE, prompt.purpose)
        assertContains(prompt.user, "iljin.cheongan")
        assertFalse("김하늘" in prompt.user)
        assertFalse("1979" in prompt.user)
    }

    @Test
    fun `분야가 없는 회원의 오늘은 기본 분야로 묻는다`() {
        val client = FakeSajuEngineClient(onToday = { EngineToday.parse(FakeEngine.response("saju-today.json")) })

        DailyFortuneGenerator(client, DailyFortuneWriter(FakeLlmClient(DailyFortuneDraft("제목", "본문", "좋은 점", "조심할 점"))))
            .generate(input, null, LocalDate.of(2027, 3, 5), Duration.ofSeconds(15))

        assertEquals("career", client.todays.single().concernField)
    }

    @Test
    fun `엔진 문장이 초고면 null로 두고 채우지 않는다`() {
        val today = response("saju-today.json")
        today["results"]["sentences"].forEach { (it as ObjectNode).putNull("text") }
        (today["results"]["luck"] as ObjectNode).put("direction", "up")
        val client = FakeSajuEngineClient(onToday = { EngineToday.parse(FakeEngine.mapper.writeValueAsString(today)) })

        val fortune = DailyFortuneGenerator(client, DailyFortuneWriter(FakeLlmClient(DailyFortuneDraft("제목", "본문", "좋은 점", "조심할 점"))))
            .generate(input, null, LocalDate.of(2027, 3, 5), Duration.ofSeconds(15))

        assertNull(fortune.headline)
        assertNull(fortune.luckyColor)
        assertNull(fortune.luckyItem)
        assertNull(fortune.luckyDirection)
    }

    @Test
    fun `일진이 다른 날짜면 쓰지 않는다`() {
        val client = FakeSajuEngineClient(onToday = { EngineToday.parse(FakeEngine.response("saju-today.json")) })

        assertThrows<EngineResultException> {
            DailyFortuneGenerator(client, DailyFortuneWriter(FakeLlmClient()))
                .generate(input, null, LocalDate.of(2027, 3, 6), Duration.ofSeconds(15))
        }
    }

    @Test
    fun `오늘에서 엔진 예외는 그대로 던진다`() {
        val client = FakeSajuEngineClient(onToday = { throw EngineUnavailableException("잠시 응답 불가") })

        assertThrows<EngineUnavailableException> {
            DailyFortuneGenerator(client, DailyFortuneWriter(FakeLlmClient()))
                .generate(input, null, LocalDate.of(2027, 3, 5), Duration.ofSeconds(15))
        }
    }

    private fun response(example: String): ObjectNode = FakeEngine.example(example)["response"] as ObjectNode
}
