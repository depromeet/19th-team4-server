package com.moun.app.api.fortune.service

import com.moun.app.api.fortune.writer.DailyFortunePrompt
import com.moun.app.api.fortune.writer.GOOD_DRAFT
import com.moun.app.api.fortune.writer.dailyFortuneWriter
import com.moun.app.api.saju.calculation.llm.FakeLlmClient
import com.moun.app.api.saju.engine.EngineResultException
import com.moun.app.client.sajuontology.EngineToday
import com.moun.app.client.sajuontology.FakeEngine
import com.moun.app.client.sajuontology.FakeSajuEngineClient
import com.moun.app.client.sajuontology.SajuEngineClient
import com.moun.app.client.sajuontology.error.EngineUnavailableException
import com.moun.app.domain.saju.calculation.ganji.Pillar
import com.moun.app.domain.saju.input.BirthDate
import com.moun.app.domain.saju.input.CalendarType
import com.moun.app.domain.saju.input.ConcernCategory
import com.moun.app.domain.saju.input.Gender
import com.moun.app.domain.saju.input.SajuInput
import com.moun.app.infra.ai.LlmClient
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
import kotlin.test.assertTrue

class DailyFortuneGeneratorTest {
    private val input = SajuInput("김하늘", Gender.FEMALE, BirthDate(1979, 12, 23), CalendarType.SOLAR, false, LocalTime.of(12, 35))

    @Test
    fun `오늘의 운세는 엔진 값과 재료로 쓴 LLM 조언을 합친다`() {
        val client = FakeSajuEngineClient(onToday = { EngineToday.parse(FakeEngine.response("saju-today.json")) })
        val llm = FakeLlmClient(GOOD_DRAFT.copy(adviceTitle = " 한 가지 일에 오래 머무는 날 "))

        val fortune = fortuneGenerator(client, llm)
            .generate(input, ConcernCategory.CAREER, LocalDate.of(2027, 3, 5), Duration.ofSeconds(15))

        assertEquals(Pillar.parse("계미"), fortune.dayPillar)
        assertEquals("방해받지 않고 나만의 작업에 집중하기 좋아요", fortune.headline)
        // 행운 색과 지니면 좋은 것은 지니면 좋은 것 문장, 행운 방향은 방위 이름이다
        assertEquals("검은색", fortune.luckyColor)
        assertEquals("수첩", fortune.luckyItem)
        assertEquals("북쪽", fortune.luckyDirection)
        // 앞뒤 공백만 걷어 내고 그대로 쓴다
        assertEquals("한 가지 일에 오래 머무는 날", fortune.generatedText.adviceTitle)
        // 그날의 이름과 비유가 든 근거 문장은 검사를 지나고 호칭 자리표는 그대로 둔다
        assertEquals(GOOD_DRAFT.adviceBasis, fortune.generatedText.adviceBasis)
        assertContains(fortune.generatedText.adviceBasis, "{form_of_address}")
        // 저장할 본문은 근거 문장과 설명 문장을 공백 하나로 잇는다
        assertEquals(GOOD_DRAFT.adviceBasis + " " + GOOD_DRAFT.adviceExplanation, fortune.generatedText.adviceBody)
        assertEquals("engine:saju.today@1.1.0", fortune.calculationEngine)
        assertEquals("career", client.todays.single().concernField)
        val prompt = llm.requests.single()
        assertEquals(DailyFortunePrompt.PURPOSE, prompt.purpose)
        assertContains(prompt.user, "iljin.cheongan")
        // 맨 앞은 일진 천간(계)의 이름과 비유이고, 재료는 쪽마다 절로 나뉘고, 오늘 한 줄은 쪽과 써 둔 문장만 싣는다
        assertTrue(
            prompt.user.startsWith(
                "[오늘 날]\n이름: 계수\n비유: 비와 이슬\n\n" +
                    "[오늘 한 줄]\n- headline, effect: favorable, sentence: 방해받지 않고 나만의 작업에 집중하기 좋아요\n\n",
            ),
        )
        assertContains(prompt.user, "[조심할 쪽 재료]\n- iljin.jiji, effect: less-favorable")
        assertTrue(prompt.user.endsWith("[고민 분야]\n직장·취업"))
        assertFalse(DailyFortunePrompt.RETRY_TITLE in prompt.user)
        assertFalse("김하늘" in prompt.user)
        assertFalse("1979" in prompt.user)
    }

    @Test
    fun `분야가 없는 회원의 오늘은 기본 분야로 묻는다`() {
        val client = FakeSajuEngineClient(onToday = { EngineToday.parse(FakeEngine.response("saju-today.json")) })

        fortuneGenerator(client, FakeLlmClient(GOOD_DRAFT))
            .generate(input, null, LocalDate.of(2027, 3, 5), Duration.ofSeconds(15))

        assertEquals("career", client.todays.single().concernField)
    }

    @Test
    fun `엔진 문장이 초고면 null로 두고 채우지 않는다`() {
        val today = response("saju-today.json")
        today["results"]["sentences"].forEach { (it as ObjectNode).putNull("text") }
        (today["results"]["luck"] as ObjectNode).put("direction", "up")
        val client = FakeSajuEngineClient(onToday = { EngineToday.parse(FakeEngine.mapper.writeValueAsString(today)) })

        val fortune = fortuneGenerator(client, FakeLlmClient(GOOD_DRAFT))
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
            fortuneGenerator(client, FakeLlmClient())
                .generate(input, null, LocalDate.of(2027, 3, 6), Duration.ofSeconds(15))
        }
    }

    @Test
    fun `오늘에서 엔진 예외는 그대로 던진다`() {
        val client = FakeSajuEngineClient(onToday = { throw EngineUnavailableException("잠시 응답 불가") })

        assertThrows<EngineUnavailableException> {
            fortuneGenerator(client, FakeLlmClient())
                .generate(input, null, LocalDate.of(2027, 3, 5), Duration.ofSeconds(15))
        }
    }

    private fun fortuneGenerator(client: SajuEngineClient, llm: LlmClient) = DailyFortuneGenerator(client, dailyFortuneWriter(llm))

    private fun response(example: String): ObjectNode = FakeEngine.example(example)["response"] as ObjectNode
}
