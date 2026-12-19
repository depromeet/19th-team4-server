package com.moun.app.api.fortune.writer

import com.moun.app.api.saju.calculation.error.SajuCalculationException
import com.moun.app.api.saju.calculation.llm.FakeLlmClient
import com.moun.app.client.sajuontology.EngineToday
import com.moun.app.client.sajuontology.FakeEngine
import com.moun.app.domain.saju.input.ConcernCategory
import com.moun.app.infra.ai.LlmClient
import com.moun.app.infra.ai.LlmRequest
import com.moun.app.infra.ai.LlmResponseException
import com.moun.app.infra.ai.LlmTimeoutException
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import tools.jackson.databind.json.JsonMapper
import java.time.Duration
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@ExtendWith(OutputCaptureExtension::class)
class DailyFortuneWriterTest {
    private val jsonMapper = JsonMapper.builder().build()

    @Test
    fun `떨어진 조각만 까닭과 함께 다시 묻고 지난 조각과 합친다`() {
        val llm = FakeLlmClient(
            GOOD_DRAFT.copy(adviceTitle = "집중", cautionPoint = "기운이 흩어지는 약속 잡기"),
            DailyFortuneDraft("한 가지 일에 오래 머무는 날", "", "", "약속을 한꺼번에 몰아 잡기"),
        )

        val writing = write(llm, ConcernCategory.WEALTH)

        assertEquals(
            GeneratedFortuneText("한 가지 일에 오래 머무는 날", GOOD_DRAFT.adviceBody, GOOD_DRAFT.goodPoint, "약속을 한꺼번에 몰아 잡기"),
            writing,
        )
        assertEquals(2, llm.requests.size)
        val first = llm.requests[0].user
        val retry = llm.requests[1].user
        assertTrue(first.endsWith("[고민 분야]\n재물"))
        // 다시 묻는 메시지는 처음 메시지(고민 분야가 끝) 뒤에 다시 쓸 조각 블록만 붙인다
        assertTrue(retry.startsWith(first + "\n\n[${DailyFortunePrompt.RETRY_TITLE}]\n"))
        val items = jsonMapper.readTree(retry.lines().last())
        assertEquals(listOf("adviceTitle", "cautionPoint"), items.values().map { it["key"].asString() })
        assertEquals("글자 수가 허용 길이를 벗어났다", items[0]["reason"].asString())
        assertEquals(2, items[0]["countedLength"].asInt())
        assertEquals("8–20", items[0]["allowedLength"].asString())
        assertEquals("쓰지 않는 말이 들어 있었다", items[1]["reason"].asString())
        // 「기운이」 속의 「운이」도 글자 그대로 걸린다
        assertEquals(listOf("운이", "기운"), items[1]["prohibitedTerms"].values().map { it.asString() })
        assertEquals(llm.requests[0].system, llm.requests[1].system)
    }

    @Test
    fun `이미 지난 조각은 다시 묻는 답에 다른 글이 와도 처음 지난 글을 지킨다`() {
        val llm = FakeLlmClient(
            GOOD_DRAFT.copy(adviceTitle = "집중"),
            GOOD_DRAFT.copy(goodPoint = "다르게 쓴 좋은 점", cautionPoint = "투자"),
        )

        val writing = write(llm)

        assertEquals(GOOD_DRAFT.adviceTitle, writing.adviceTitle)
        assertEquals(GOOD_DRAFT.goodPoint, writing.goodPoint)
        assertEquals(GOOD_DRAFT.cautionPoint, writing.cautionPoint)
        assertEquals(2, llm.requests.size)
    }

    @Test
    fun `다시 쓴 답이 비면 다음 요청에는 앞의 까닭과 글을 싣고 로그에는 비었다고 남긴다`(output: CapturedOutput) {
        val llm = FakeLlmClient(
            GOOD_DRAFT.copy(goodPoint = "주식 살펴보기"),
            GOOD_DRAFT.copy(goodPoint = " "),
            GOOD_DRAFT,
        )

        val writing = write(llm)

        assertEquals(GOOD_DRAFT.goodPoint, writing.goodPoint)
        assertEquals(3, llm.requests.size)
        assertEquals(llm.requests[1].user, llm.requests[2].user)
        val item = jsonMapper.readTree(llm.requests[2].user.lines().last()).single()
        assertEquals("쓰지 않는 말이 들어 있었다", item["reason"].asString())
        assertEquals(listOf("주식"), item["prohibitedTerms"].values().map { it.asString() })
        assertEquals("주식 살펴보기", item["previous"].asString())
        assertContains(output.all, "attempt=1, reason=글 검사: goodPoint=PROHIBITED_TERM")
        assertContains(output.all, "attempt=2, reason=글 검사: goodPoint=EMPTY")
    }

    @Test
    fun `다시 묻는 중에 시간이 다 되면 시간 초과로 끝내고 둘째 호출에는 남은 시간만 넘긴다`() {
        val requests = mutableListOf<LlmRequest>()
        // 첫 호출은 바로 떨어지는 글을 주고, 둘째 호출은 받은 제한 시간을 다 쓴다
        val llm = object : LlmClient {
            override fun <T : Any> generate(request: LlmRequest, responseType: Class<T>): T {
                requests += request
                if (requests.size == 2) Thread.sleep(request.timeout.toMillis() + 1)
                return responseType.cast(GOOD_DRAFT.copy(goodPoint = "집중"))
            }
        }

        assertThrows<LlmTimeoutException> {
            write(llm, timeout = Duration.ofMillis(700))
        }

        assertEquals(2, requests.size)
        assertTrue(requests[1].timeout < requests[0].timeout, "${requests.map { it.timeout }}")
    }

    @Test
    fun `세 번 물어도 떨어진 조각이 남으면 대신 넣는 글 없이 실패하고 로그와 예외에 글을 남기지 않는다`(output: CapturedOutput) {
        val texts = listOf("좋은 일", "주식 살펴보기", "good 살펴보기")
        val llm = FakeLlmClient(*texts.map { GOOD_DRAFT.copy(goodPoint = it) }.toTypedArray(), GOOD_DRAFT)

        val failure = assertThrows<SajuCalculationException> {
            write(llm)
        }

        assertEquals(3, llm.requests.size)
        assertContains(failure.message!!, "goodPoint=CHARACTER")
        listOf("goodPoint=LENGTH", "goodPoint=PROHIBITED_TERM", "goodPoint=CHARACTER").forEach { assertContains(output.all, it) }
        // 떨어진 글도 지난 글도 로그와 예외 메시지에 남기지 않는다
        (texts + GOOD_DRAFT.adviceTitle + GOOD_DRAFT.adviceBody).forEach { text ->
            assertFalse(text in failure.message!!, text)
            assertFalse(text in output.all, text)
        }
    }

    @Test
    fun `읽지 못한 응답도 한 번으로 세고 같은 조각을 다시 묻는다`() {
        val llm = FakeLlmClient(
            GOOD_DRAFT.copy(adviceBody = "짧은 본문"),
            LlmResponseException(DailyFortunePrompt.PURPOSE, "invalid_json"),
            GOOD_DRAFT,
        )

        val writing = write(llm)

        assertEquals(GOOD_DRAFT.adviceBody, writing.adviceBody)
        assertEquals(3, llm.requests.size)
        assertEquals(llm.requests[1].user, llm.requests[2].user)
        val items = jsonMapper.readTree(llm.requests[2].user.lines().last())
        assertEquals(listOf("adviceBody"), items.values().map { it["key"].asString() })
    }

    @Test
    fun `읽지 못한 응답이 세 번이면 실패한다`() {
        val broken = LlmResponseException(DailyFortunePrompt.PURPOSE, "invalid_json")
        val llm = FakeLlmClient(broken, broken, broken, GOOD_DRAFT)

        assertThrows<SajuCalculationException> {
            write(llm)
        }
        assertEquals(3, llm.requests.size)
    }

    private fun write(
        llm: LlmClient,
        concern: ConcernCategory = ConcernCategory.CAREER,
        timeout: Duration = Duration.ofSeconds(15),
    ): GeneratedFortuneText = dailyFortuneWriter(llm).write(TODAY.materials, concern, timeout)

    private companion object {
        /** 일진이 계미인 날 */
        val TODAY = EngineToday.parse(FakeEngine.response("saju-today.json"))
    }
}
