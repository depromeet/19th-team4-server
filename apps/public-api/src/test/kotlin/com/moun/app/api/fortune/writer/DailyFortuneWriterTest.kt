package com.moun.app.api.fortune.writer

import com.moun.app.api.saju.analysis.service.FormOfAddress
import com.moun.app.api.saju.calculation.error.SajuCalculationException
import com.moun.app.api.saju.calculation.llm.FakeLlmClient
import com.moun.app.client.sajuontology.EngineToday
import com.moun.app.client.sajuontology.FakeEngine
import com.moun.app.domain.saju.calculation.ganji.HeavenlyStem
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
            DailyFortuneDraft("한 가지 일에 오래 머무는 날", "", "", "", "약속을 한꺼번에 몰아 잡기"),
        )

        val writing = write(llm, ConcernCategory.WEALTH)

        assertEquals(
            GeneratedFortuneText(
                "한 가지 일에 오래 머무는 날", GOOD_DRAFT.adviceBasis, GOOD_DRAFT.adviceExplanation,
                GOOD_DRAFT.goodPoint, "약속을 한꺼번에 몰아 잡기",
            ),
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
    fun `근거 문장만 떨어지면 그 조각만 다시 묻고 걸린 낱말은 세지 않는다`() {
        val basis = "비와 이슬을 닮은 계수의 날이에요. {form_of_address}에게 잘 맞는 기운이라 차분히 머물기 좋아요."
        val llm = FakeLlmClient(
            GOOD_DRAFT.copy(adviceBasis = "비와 이슬을 닮은 [계수]의 날이에요. 기운이 잘 맞는 하루예요."),
            DailyFortuneDraft("", basis, "", "", ""),
        )

        val writing = write(llm)

        assertEquals(
            GeneratedFortuneText(GOOD_DRAFT.adviceTitle, basis, GOOD_DRAFT.adviceExplanation, GOOD_DRAFT.goodPoint, GOOD_DRAFT.cautionPoint),
            writing,
        )
        assertEquals(2, llm.requests.size)
        val items = jsonMapper.readTree(llm.requests[1].user.lines().last())
        assertEquals(listOf("adviceBasis"), items.values().map { it["key"].asString() })
        assertEquals("이 조각에 쓸 수 없는 글자가 있었다(「지킬 것」의 글자 줄)", items[0]["reason"].asString())
        assertEquals("25–75", items[0]["allowedLength"].asString())
        // 근거 문장은 금지어를 보지 않아 「기운」이 있어도 걸린 낱말이 비어 있다
        assertEquals(0, items[0]["prohibitedTerms"].size())
        assertEquals(0, items[0]["missingTerms"].size())
    }

    @Test
    fun `근거 문장에 그날의 이름이나 비유가 빠지거나 다른 날의 이름이면 빠진 낱말과 함께 다시 묻는다`() {
        mapOf(
            "비와 이슬 같은 날이에요. {form_of_address}에게 잘 맞아서 차분히 머물기 좋아요." to listOf("계수"),
            "오늘은 계수의 날이에요. {form_of_address}에게 잘 맞아서 차분히 머물기 좋아요." to listOf("비와 이슬"),
            "큰 나무를 닮은 갑목의 날이에요. {form_of_address}에게 잘 맞아서 차분히 머물기 좋아요." to listOf("계수", "비와 이슬"),
        ).forEach { (basis, missing) ->
            val llm = FakeLlmClient(GOOD_DRAFT.copy(adviceBasis = basis), GOOD_DRAFT)

            val writing = write(llm)

            assertEquals(GOOD_DRAFT.adviceBasis, writing.adviceBasis)
            val item = jsonMapper.readTree(llm.requests[1].user.lines().last()).single()
            assertEquals("adviceBasis", item["key"].asString())
            assertEquals("꼭 들어가야 하는 낱말이 빠졌다", item["reason"].asString())
            assertEquals(missing, item["missingTerms"].values().map { it.asString() })
            assertEquals(basis, item["previous"].asString())
        }
    }

    @Test
    fun `근거 문장에 한자가 있으면 떨어진다`() {
        val llm = FakeLlmClient(GOOD_DRAFT.copy(adviceBasis = GOOD_DRAFT.adviceBasis.replace("계수", "계수(癸水)")), GOOD_DRAFT)

        val writing = write(llm)

        assertEquals(GOOD_DRAFT.adviceBasis, writing.adviceBasis)
        val item = jsonMapper.readTree(llm.requests[1].user.lines().last()).single()
        assertEquals("이 조각에 쓸 수 없는 글자가 있었다(「지킬 것」의 글자 줄)", item["reason"].asString())
    }

    @Test
    fun `근거 문장의 자리표 뒤에 붙은 님은 떼어 호칭의 님과 겹치지 않는다`() {
        val llm = FakeLlmClient(GOOD_DRAFT.copy(adviceBasis = GOOD_DRAFT.adviceBasis.replace("{form_of_address}", "{form_of_address}님")))

        val writing = write(llm)

        assertEquals(GOOD_DRAFT.adviceBasis, writing.adviceBasis)
        assertFalse("님님" in checkNotNull(FormOfAddress.fill(writing.adviceBody, FormOfAddress.of("김하늘"))))
        assertEquals(1, llm.requests.size)
    }

    @Test
    fun `설명 문장에 사주 낱말이나 호칭 자리표가 있으면 떨어진다`() {
        val llm = FakeLlmClient(
            GOOD_DRAFT.copy(adviceExplanation = "물 기운을 살려 알림을 끄고 한 시간씩 일해 보세요.", goodPoint = "{form_of_address} 집중"),
            DailyFortuneDraft("", "", GOOD_DRAFT.adviceExplanation, GOOD_DRAFT.goodPoint, ""),
        )

        val writing = write(llm)

        assertEquals(GOOD_DRAFT.adviceExplanation, writing.adviceExplanation)
        val items = jsonMapper.readTree(llm.requests[1].user.lines().last())
        assertEquals(listOf("adviceExplanation", "goodPoint"), items.values().map { it["key"].asString() })
        assertEquals("쓰지 않는 말이 들어 있었다", items[0]["reason"].asString())
        assertContains(items[0]["prohibitedTerms"].values().map { it.asString() }, "기운")
        assertEquals("이 조각에 쓸 수 없는 글자가 있었다(「지킬 것」의 글자 줄)", items[1]["reason"].asString())
    }

    @Test
    fun `설명이 두 문장이면 그 조각만 다시 묻고 본문은 세 문장을 넘지 않는다`() {
        val llm = FakeLlmClient(
            GOOD_DRAFT.copy(adviceExplanation = "저녁에 가계부를 펴 보세요. 이번 주 예산을 적어 보세요."),
            DailyFortuneDraft("", "", GOOD_DRAFT.adviceExplanation, "", ""),
        )

        val writing = write(llm)

        assertEquals("${GOOD_DRAFT.adviceBasis} ${GOOD_DRAFT.adviceExplanation}", writing.adviceBody)
        val item = jsonMapper.readTree(llm.requests[1].user.lines().last()).single()
        assertEquals("adviceExplanation", item["key"].asString())
        assertEquals("문장이 너무 많았다(「근거 문장」은 두 문장, 「설명 문장」은 한 문장까지)", item["reason"].asString())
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
        (texts + GOOD_DRAFT.adviceTitle + GOOD_DRAFT.adviceBasis + GOOD_DRAFT.adviceExplanation).forEach { text ->
            assertFalse(text in failure.message!!, text)
            assertFalse(text in output.all, text)
        }
    }

    @Test
    fun `읽지 못한 응답도 한 번으로 세고 같은 조각을 다시 묻는다`() {
        val llm = FakeLlmClient(
            GOOD_DRAFT.copy(adviceExplanation = "짧은 본문"),
            LlmResponseException(DailyFortunePrompt.PURPOSE, "invalid_json"),
            GOOD_DRAFT,
        )

        val writing = write(llm)

        assertEquals(GOOD_DRAFT.adviceExplanation, writing.adviceExplanation)
        assertEquals(3, llm.requests.size)
        assertEquals(llm.requests[1].user, llm.requests[2].user)
        val items = jsonMapper.readTree(llm.requests[2].user.lines().last())
        assertEquals(listOf("adviceExplanation"), items.values().map { it["key"].asString() })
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
    ): GeneratedFortuneText = dailyFortuneWriter(llm).write(TODAY.materials, concern, HeavenlyStem.GYE, timeout)

    private companion object {
        /** 일진이 계미인 날 */
        val TODAY = EngineToday.parse(FakeEngine.response("saju-today.json"))
    }
}
