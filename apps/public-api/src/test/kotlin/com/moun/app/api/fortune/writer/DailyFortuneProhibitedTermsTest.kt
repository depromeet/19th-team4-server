package com.moun.app.api.fortune.writer

import com.moun.app.api.fortune.generatedtext.GeneratedTextRejection.Reason
import com.moun.app.api.fortune.generatedtext.GeneratedTextRule
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 오늘의 운세 글 금지어 목록의 꼴과, 앱이 쓰는 창구·검사기가 이 목록을 보는지 확인한다 */
class DailyFortuneProhibitedTermsTest {
    private val policy = DailyFortuneProhibitedTerms.POLICY

    @Test
    fun `갈래 id가 겹치지 않고 갈래마다 낱말과 대신 쓸 말이 있다`() {
        assertTrue(policy.categories.size >= 2)
        assertEquals(policy.categories.size, policy.categories.map { it.id }.toSet().size)
        policy.categories.forEach { category ->
            assertTrue(category.terms.isNotEmpty(), category.id)
            assertTrue(category.alternatives.isNotEmpty(), category.id)
        }
    }

    @Test
    fun `빈 낱말이 없다`() {
        val words = policy.categories.flatMap { it.terms + it.alternatives }

        words.forEach { word -> assertTrue(word.isNotBlank(), "빈 낱말: [$word]") }
    }

    @Test
    fun `오늘의 운세 글 금지어 목록은 엔진 풀이 말을 막고 흔한 말은 받는다`() {
        val configuration = DailyFortuneWriterConfig()
        val configured = configuration.generatedTextChecker(configuration.prohibitedTermPolicyProvider())
        val rule = GeneratedTextRule(6, 20)

        listOf("글자", "작용", "기운", "오행", "십신", "상극", "운이", "투자", "부적을", "굿판", "채워 줘요").forEach { word ->
            assertEquals(Reason.PROHIBITED_TERM, configured.check(filler(8) + word, rule)?.reason, word)
        }
        listOf(
            "회의 예정인 안건", "일관성", "필요한 서류", "굿즈", "부족한 잠", "일정관리", "개인성과",
            "상관없어요", "바쁜 편인데", "감정인지", "일상생활", "다음주를", "부적절한 농담", "부적합",
        ).forEach { phrase ->
            assertNull(configured.check(filler(6) + " " + phrase, rule), phrase)
        }
    }

    private fun filler(length: Int) = "시험" + "가".repeat(length - 2)
}
