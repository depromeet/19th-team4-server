package com.moun.app.api.fortune.generatedtext

import com.moun.app.api.fortune.generatedtext.GeneratedTextRejection.Reason
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 규칙마다 그 규칙을 어긴 글을 하나씩 넣어 본다. 글은 화면 문장이 아니라 글자 수를 맞춘 자리 글이다 */
class GeneratedTextCheckerTest {
    private val checker = GeneratedTextChecker(ProhibitedTermPolicyProvider { policy(listOf("금칙")) })
    private val rule = GeneratedTextRule(6, 20)

    @Test
    fun `꼴에 맞는 글은 지난다`() {
        assertNull(checker.check(filler(10), rule))
        assertNull(checker.check("  " + filler(10) + "  ", rule))
        assertNull(checker.check(filler(4) + " 12%, 괜찮아요!", rule))
    }

    @Test
    fun `비었거나 길이가 범위 밖이면 떨어진다`() {
        assertEquals(Reason.EMPTY, checker.check("", rule)?.reason)
        assertEquals(Reason.EMPTY, checker.check("   ", rule)?.reason)
        assertEquals(Reason.LENGTH, checker.check(filler(5), rule)?.reason)
        assertEquals(Reason.LENGTH, checker.check(filler(21), rule)?.reason)
    }

    @Test
    fun `길이는 가운데 공백까지 센다`() {
        assertNull(checker.check("가 가 가 가 가 가 가 가 가 가", rule))
        assertEquals(Reason.LENGTH, checker.check("가 가 가 가 가 가 가 가 가 가 가", rule)?.reason)
    }

    @Test
    fun `정하지 않은 글자, 자리표, 괄호, 낫표가 있으면 떨어진다`() {
        assertEquals(Reason.CHARACTER, checker.check(filler(8) + "test", rule)?.reason)
        assertEquals(Reason.CHARACTER, checker.check(filler(2) + "{form_of_address}", rule)?.reason)
        assertEquals(Reason.CHARACTER, checker.check(filler(8) + "[test]", rule)?.reason)
        assertEquals(Reason.CHARACTER, checker.check(filler(8) + "「가」", rule)?.reason)
        assertEquals(Reason.CHARACTER, checker.check(filler(8) + "日", rule)?.reason)
        assertEquals(Reason.CHARACTER, checker.check(filler(8) + "٣", rule)?.reason)
    }

    @Test
    fun `둥근 따옴표와 짧은 줄표를 받는다`() {
        assertNull(checker.check("“시험” ‘가가’ 1–2시", rule))
    }

    @Test
    fun `금지어가 있으면 떨어지고 다른 낱말 속에 있어도 떨어진다`() {
        assertEquals(Reason.PROHIBITED_TERM, checker.check(filler(8) + "금칙", rule)?.reason)
        assertEquals(Reason.PROHIBITED_TERM, checker.check(filler(8) + "금칙어사전", rule)?.reason)
    }

    @Test
    fun `금지어는 목록의 차례로 찾고 겹치는 낱말은 한 번만 준다`() {
        val policy = ProhibitedTermPolicy(
            listOf(ProhibitedTermCategory("first", listOf("운이", "굿판")), ProhibitedTermCategory("second", listOf("굿판", "사과"))),
        )

        assertEquals(listOf("운이", "굿판", "사과"), policy.findMatches("사과 굿판 행운이 굿판"))
        assertEquals(emptyList(), policy.findMatches("시험 굿즈 시험"))
    }

    @Test
    fun `떨어지면 까닭과 함께 센 글자 수와 걸린 낱말을 준다`() {
        assertEquals(
            GeneratedTextRejection(Reason.PROHIBITED_TERM, countedLength = 10, prohibitedTerms = listOf("금칙")),
            checker.check("  가가가 금칙 나나나  ", rule),
        )
        // 까닭은 처음 걸린 하나지만 걸린 낱말은 빠뜨리지 않는다
        assertEquals(
            GeneratedTextRejection(Reason.LENGTH, countedLength = 2, prohibitedTerms = listOf("금칙")),
            checker.check("금칙", rule),
        )
        assertEquals(GeneratedTextRejection(Reason.EMPTY, countedLength = 0), checker.check("  ", rule))
    }

    @Test
    fun `금지어를 보지 않는 조각은 다른 검사를 그대로 한다`() {
        val sajuRule = GeneratedTextRule(6, 20, checksProhibitedTerms = false)

        assertNull(checker.check(filler(8) + "금칙", sajuRule))
        assertEquals(Reason.EMPTY, checker.check("  ", sajuRule)?.reason)
        assertEquals(Reason.LENGTH, checker.check(filler(5), sajuRule)?.reason)
        listOf("test", "[가]", "{가}", "「가」", "٣", "日").forEach { text ->
            assertEquals(Reason.CHARACTER, checker.check(filler(8) + text, sajuRule)?.reason, text)
        }
        // 떨어져도 다시 묻는 블록에 걸린 낱말이 실리지 않는다
        assertEquals(GeneratedTextRejection(Reason.LENGTH, countedLength = 21), checker.check(filler(19) + "금칙", sajuRule))
    }

    @Test
    fun `정한 문장 수를 넘으면 떨어지고 소수점과 말줄임표에서는 문장을 나누지 않는다`() {
        val one = GeneratedTextRule(6, 40, maxSentences = 1)
        val two = GeneratedTextRule(6, 40, maxSentences = 2)

        listOf("시험을 봐요. 가가가요.", "시험을 볼까요? 가가가요", "시험을 봐요!  가가가요.").forEach { text ->
            assertEquals(Reason.SENTENCE_COUNT, checker.check(text, one)?.reason, text)
            assertNull(checker.check(text, two), text)
            assertNull(checker.check(text, GeneratedTextRule(6, 40)), text)
        }
        assertEquals(Reason.SENTENCE_COUNT, checker.check("시험을 봐요. 가가요. 나나요.", two)?.reason)
        listOf("시험을 1.5배로 봐요.", "시험을 보고… 가가가요.", "시험을 봐요?!").forEach { assertNull(checker.check(it, one), it) }
    }

    @Test
    fun `꼭 들어갈 낱말이 하나라도 빠지면 떨어지고 빠진 낱말을 함께 준다`() {
        val required = listOf("시험", "나나")

        assertNull(checker.check(filler(8) + "나나", rule, required))
        assertEquals(
            GeneratedTextRejection(Reason.MISSING_TERM, countedLength = 8, missingTerms = listOf("나나")),
            checker.check(filler(8), rule, required),
        )
        assertEquals(required, checker.check("", rule, required)?.missingTerms)
        // 글자 다음, 금지어 앞에서 본다
        assertEquals(Reason.CHARACTER, checker.check(filler(8) + "日", rule, required)?.reason)
        assertEquals(Reason.MISSING_TERM, checker.check(filler(8) + "금칙", rule, required)?.reason)
        assertEquals(Reason.PROHIBITED_TERM, checker.check(filler(8) + "나나 금칙", rule, required)?.reason)
    }

    @Test
    fun `창구가 바뀐 목록을 주면 검사가 새 목록을 따른다`() {
        var current = policy(listOf("금칙"))
        val changing = GeneratedTextChecker { current }
        val text = filler(8) + "새금지"

        assertNull(changing.check(text, rule))

        current = policy(listOf("새금지"))

        assertEquals(
            GeneratedTextRejection(Reason.PROHIBITED_TERM, countedLength = 11, prohibitedTerms = listOf("새금지")),
            changing.check(text, rule),
        )
        assertNull(changing.check(filler(8) + "금칙", rule))
    }

    private fun policy(terms: List<String>) = ProhibitedTermPolicy(listOf(ProhibitedTermCategory("test", terms)))

    private fun filler(length: Int) = "시험" + "가".repeat(length - 2)
}
