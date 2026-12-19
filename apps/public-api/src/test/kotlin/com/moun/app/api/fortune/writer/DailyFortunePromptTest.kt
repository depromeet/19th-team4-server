package com.moun.app.api.fortune.writer

import com.moun.app.api.fortune.generatedtext.GeneratedTextChecker
import com.moun.app.api.fortune.generatedtext.GeneratedTextRejection
import com.moun.app.api.fortune.generatedtext.GeneratedTextRejection.Reason
import com.moun.app.api.fortune.generatedtext.ProhibitedTermCategory
import com.moun.app.api.fortune.generatedtext.ProhibitedTermPolicy
import com.moun.app.api.fortune.generatedtext.ProhibitedTermPolicyProvider
import com.moun.app.client.sajuontology.EngineToday
import com.moun.app.domain.saju.input.ConcernCategory
import org.junit.jupiter.api.Test
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** 조언 지시문이 금지어 목록, 조각 길이와 어긋나지 않는지 본다 */
class DailyFortunePromptTest {
    private val jsonMapper = JsonMapper.builder().build()
    private val policy = DailyFortuneProhibitedTerms.POLICY
    private val provider = ProhibitedTermPolicyProvider { policy }
    private val checker = GeneratedTextChecker(provider)
    private val prompt = DailyFortunePrompt(provider)

    @Test
    fun `목록의 갈래마다 낱말과 대신 쓸 말이 지시문의 한 줄에 그대로 실린다`() {
        assertEquals(policy.categories.map { "| ${it.terms.joinToString(", ")} | ${it.alternatives.joinToString(", ")} |" }, tableRows(prompt.system()))
        assertFalse(prompt.system().contains("{{"))
    }

    @Test
    fun `목록이 같으면 기억해 둔 지시문을 주고 창구가 바뀐 목록을 주면 새 목록으로 다시 만든다`() {
        var current = policy
        val changing = DailyFortunePrompt(ProhibitedTermPolicyProvider { current })
        val first = changing.system()

        assertSame(first, changing.system())
        assertEquals(prompt.system(), first)

        current = ProhibitedTermPolicy(listOf(ProhibitedTermCategory("test", listOf("새금지"), listOf("새말"))))
        val changed = changing.system()

        assertNotSame(first, changed)
        assertEquals(listOf("| 새금지 | 새말 |"), tableRows(changed))
        assertEquals(first.substringBefore("| 쓰지 않는 말 |"), changed.substringBefore("| 쓰지 않는 말 |"))
        assertSame(changed, changing.system())
    }

    @Test
    fun `대신 쓸 말은 금지어에 걸리지 않는다`() {
        policy.categories.flatMap { it.alternatives }.forEach { word -> assertEquals(emptyList(), policy.findMatches(word), word) }
    }

    @Test
    fun `조각 표의 허용 길이는 검사 규칙과 같다`() {
        DailyFortunePiece.entries.forEach { piece ->
            assertContains(prompt.system(), "| ${piece.key} | ")
            assertContains(prompt.system(), " | ${piece.rule.minLength}–${piece.rule.maxLength}자 | ")
        }
    }

    @Test
    fun `예시 글은 네 조각 모두 글 검사를 지난다`() {
        val example = jsonMapper.readTree(prompt.system().substringAfter("```json\n").substringBefore("```"))

        assertEquals(DailyFortunePiece.entries.map { it.key }.toSet(), example.propertyNames().toSet())
        DailyFortunePiece.entries.forEach { piece ->
            val text = example[piece.key].asString()
            assertNull(checker.check(text, piece.rule), "$piece: $text")
        }
    }

    @Test
    fun `사용자 메시지는 재료와 고민 분야 이름만 싣는다`() {
        val materials = listOf(
            EngineToday.Material("iljin.cheongan", "favorable", "새로 시작하는 일", listOf("까닭 하나", "까닭 둘"), null),
            EngineToday.Material("day-energy", null, null, emptyList(), "써 둔 문장"),
        )

        val user = prompt.user(materials, ConcernCategory.STUDY)

        assertEquals(
            """
            [엔진 재료]
            - iljin.cheongan, effect: favorable, plain_meaning: 새로 시작하는 일, reasons: 까닭 하나 / 까닭 둘
            - day-energy, sentence: 써 둔 문장

            [고민 분야]
            학업·시험
            """.trimIndent(),
            user,
        )
    }

    @Test
    fun `다시 쓸 조각 블록은 까닭, 걸린 낱말, 센 수와 허용 길이, 앞의 글을 JSON 한 줄로 싣는다`() {
        val previous = "시험 \"따옴표\"\n줄바꿈 기운"
        val rejected = RejectedPiece(
            DailyFortunePiece.GOOD_POINT,
            GeneratedTextRejection(Reason.PROHIBITED_TERM, countedLength = 12, prohibitedTerms = listOf("기운")),
            previous,
        )

        val note = prompt.retryNote(listOf(rejected))

        assertTrue(note.startsWith("[${DailyFortunePrompt.RETRY_TITLE}]\n"))
        assertEquals(3, note.lines().size)
        val item = jsonMapper.readTree(note.lines().last()).single()
        assertEquals(listOf("key", "reason", "prohibitedTerms", "countedLength", "allowedLength", "previous"), item.propertyNames().toList())
        assertEquals("goodPoint", item["key"].asString())
        assertEquals("쓰지 않는 말이 들어 있었다", item["reason"].asString())
        assertEquals(listOf("기운"), item["prohibitedTerms"].values().map { it.asString() })
        assertEquals(12, item["countedLength"].asInt())
        assertEquals("6–20", item["allowedLength"].asString())
        assertEquals(previous, item["previous"].asString())
        // 떨어진 글은 로그에 찍혀도 남지 않는다
        assertFalse("따옴표" in rejected.toString())
    }

    private fun tableRows(system: String): List<String> =
        system.substringAfter("| 쓰지 않는 말 | 대신 쓸 말 |\n|---|---|\n").substringBefore("\n\n").lines()
}
