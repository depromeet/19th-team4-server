package com.moun.app.api.fortune.writer

import com.moun.app.api.fortune.generatedtext.GeneratedTextChecker
import com.moun.app.api.fortune.generatedtext.GeneratedTextRejection
import com.moun.app.api.fortune.generatedtext.GeneratedTextRejection.Reason
import com.moun.app.api.fortune.generatedtext.ProhibitedTermCategory
import com.moun.app.api.fortune.generatedtext.ProhibitedTermPolicy
import com.moun.app.api.fortune.generatedtext.ProhibitedTermPolicyProvider
import com.moun.app.api.saju.analysis.service.FormOfAddress
import com.moun.app.client.sajuontology.EngineToday
import com.moun.app.domain.saju.calculation.ganji.HeavenlyStem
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
    fun `지시문과 검사가 정한 문장 수가 같고 본문은 세 문장까지다`() {
        assertContains(prompt.system().substringAfter("## 근거 문장").substringBefore("## 설명 문장"), "두 문장을 넘기지 않는다")
        assertContains(prompt.system().substringAfter("## 설명 문장").substringBefore("## 지킬 것"), "한 문장으로 쓴다")
        assertEquals(2, DailyFortunePiece.ADVICE_BASIS.rule.maxSentences)
        assertEquals(1, DailyFortunePiece.ADVICE_EXPLANATION.rule.maxSentences)
    }

    @Test
    fun `예시 글은 다섯 조각 모두 글 검사를 지난다`() {
        val example = jsonMapper.readTree(prompt.system().substringAfter("```json\n").substringBefore("```"))

        assertEquals(DailyFortunePiece.entries.map { it.key }, example.propertyNames().toList())
        DailyFortunePiece.entries.forEach { piece ->
            val text = example[piece.key].asString()
            // 근거 문장의 호칭 자리표는 만드는 쪽처럼 「당신」으로 바꿔 검사한다
            val checked = if (piece == DailyFortunePiece.ADVICE_BASIS) text.replace(FormOfAddress.PLACEHOLDER, "당신") else text
            val requiredTerms = if (piece == DailyFortunePiece.ADVICE_BASIS) prompt.requiredBasisTerms(HeavenlyStem.GAP) else emptyList()
            assertNull(checker.check(checked, piece.rule, requiredTerms), "$piece: $text")
        }
    }

    @Test
    fun `근거 문장은 금지어를 받지만 한자는 받지 않고 설명 문장은 금지어에 걸린다`() {
        val basis = DailyFortunePiece.ADVICE_BASIS.rule
        val explanation = DailyFortunePiece.ADVICE_EXPLANATION.rule
        val text = "논밭을 닮은 기토의 날이에요. 당신에게 편한 기운이라 배운 것을 차분히 다지기 좋아요."

        assertNull(checker.check(text, basis))
        assertEquals(Reason.PROHIBITED_TERM, checker.check("흙 기운을 살려 책상 정리부터 해 보세요.", explanation)?.reason)
        assertEquals(Reason.CHARACTER, checker.check(text + " good", basis)?.reason)
        assertEquals(Reason.CHARACTER, checker.check(text.replace("논밭", "[논밭]"), basis)?.reason)
        assertEquals(Reason.CHARACTER, checker.check(text.replace("기토", "己土"), basis)?.reason)
        assertEquals(Reason.LENGTH, checker.check(text.padEnd(76, '가'), basis)?.reason)
        assertEquals(Reason.LENGTH, checker.check("논밭을 닮은 기토의 날이에요.", basis)?.reason)
    }

    @Test
    fun `사용자 메시지는 오늘 날을 맨 앞에 싣고 재료를 오늘 한 줄, 좋은 쪽, 조심할 쪽, 어느 쪽도 아님 차례의 절로 나누고 고민 분야를 맨 끝에 싣는다`() {
        val materials = listOf(
            EngineToday.Material("iljin.cheongan", "less-favorable", "차분히 배우는 일", listOf("까닭 하나", "까닭 둘"), null),
            EngineToday.Material("mission-energy", "neutral", "일상 행동으로 챙기는 일", emptyList(), null),
            EngineToday.Material("iljin.jiji", "favorable", "끝까지 밀고 가는 일", listOf("까닭 셋"), null),
            EngineToday.Material("headline", "less-favorable", "쉬운 뜻", listOf("까닭 넷"), "준비만 오래 하기 쉬운 날이에요"),
            EngineToday.Material("day-energy", null, null, emptyList(), "써 둔 문장"),
        )

        val user = prompt.user(materials, ConcernCategory.STUDY, HeavenlyStem.GI)

        assertEquals(
            """
            [오늘 날]
            이름: 기토
            비유: 논밭

            [오늘 한 줄]
            - headline, effect: less-favorable, sentence: 준비만 오래 하기 쉬운 날이에요

            [좋은 쪽 재료]
            - iljin.jiji, effect: favorable, plain_meaning: 끝까지 밀고 가는 일, reasons: 까닭 셋

            [조심할 쪽 재료]
            - iljin.cheongan, effect: less-favorable, plain_meaning: 차분히 배우는 일, reasons: 까닭 하나 / 까닭 둘

            [어느 쪽도 아닌 재료]
            - mission-energy, effect: neutral, plain_meaning: 일상 행동으로 챙기는 일
            - day-energy, sentence: 써 둔 문장

            [고민 분야]
            학업·시험
            """.trimIndent(),
            user,
        )
    }

    @Test
    fun `빈 절은 싣지 않고 오늘 한 줄이 없으면 그 절도 없다`() {
        val materials = listOf(
            EngineToday.Material("iljin.cheongan", "favorable", "새로 시작하는 일", emptyList(), null),
        )

        val user = prompt.user(materials, ConcernCategory.CAREER, HeavenlyStem.GAP)

        assertEquals(
            """
            [오늘 날]
            이름: 갑목
            비유: 큰 나무

            [좋은 쪽 재료]
            - iljin.cheongan, effect: favorable, plain_meaning: 새로 시작하는 일

            [고민 분야]
            직장·취업
            """.trimIndent(),
            user,
        )
        assertEquals(
            "[오늘 날]\n이름: 갑목\n비유: 큰 나무\n\n[고민 분야]\n직장·취업",
            prompt.user(emptyList(), ConcernCategory.CAREER, HeavenlyStem.GAP),
        )
    }

    @Test
    fun `오늘 한 줄은 그 절에만 실리고 다른 절에 다시 나오지 않는다`() {
        val materials = listOf(
            EngineToday.Material("headline", "favorable", null, emptyList(), "집중하기 좋아요"),
            EngineToday.Material("iljin.cheongan", "favorable", "새로 시작하는 일", emptyList(), null),
        )

        val user = prompt.user(materials, ConcernCategory.CAREER, HeavenlyStem.IM)

        assertEquals(1, Regex("- headline").findAll(user).count())
        assertTrue(
            user.startsWith(
                "[오늘 날]\n이름: 임수\n비유: 큰 강물\n\n" +
                    "[오늘 한 줄]\n- headline, effect: favorable, sentence: 집중하기 좋아요\n\n[좋은 쪽 재료]\n- iljin.cheongan",
            ),
        )
    }

    @Test
    fun `오늘 날의 이름과 비유는 천간마다 다르고 한글로만 되어 있으며 사용자 메시지에 실은 그대로가 근거 문장에 꼭 들어갈 낱말이다`() {
        val terms = HeavenlyStem.entries.map { stem ->
            val required = prompt.requiredBasisTerms(stem)
            val day = prompt.user(emptyList(), ConcernCategory.CAREER, stem).lines()
            assertEquals(listOf("[오늘 날]", "이름: ${required[0]}", "비유: ${required[1]}", ""), day.take(4))
            assertEquals(2, required.size)
            required
        }

        assertEquals(10, terms.map { it[0] }.toSet().size)
        assertEquals(10, terms.map { it[1] }.toSet().size)
        terms.flatten().forEach { word -> assertTrue(word.all { it in '가'..'힣' || it == ' ' }, word) }
        // 어느 날의 낱말도 다른 날의 글에서 지나지 않는다
        terms.forEach { day ->
            val text = "${day[1]} 같은 ${day[0]}의 날이에요. 차분히 다지기 좋아요."
            assertEquals(listOf(day), terms.filter { checker.check(text, DailyFortunePiece.ADVICE_BASIS.rule, it) == null })
        }
    }

    @Test
    fun `지시문의 재료 읽기 절에 방향 규칙 다섯 줄이 effect 줄 바로 뒤에 있다`() {
        val reading = prompt.system().substringAfter("## 엔진 재료 읽기\n\n").substringBefore("\n\n## ").lines()
        val effectLine = reading.indexOfFirst { it.startsWith("- 읽을 것은 effect 값") }

        assertEquals(
            listOf(
                "- 조심할 쪽 재료의 쉬운 뜻은 그 성향이 지나치거나 엇나가는 모습으로 읽는다. 조심할 쪽 재료로 「~하기 좋은 날」「~하기 좋아요」를 쓰지 않는다.",
                "- 조언 제목과 근거 문장은 [오늘 한 줄]과 같은 쪽으로 쓴다. 오늘 한 줄이 조심할 쪽이면 설명 문장은 그 모습을 피하는 행동을 권한다.",
                "- goodPoint는 좋은 쪽 재료(없으면 오늘 한 줄의 반대 모습)에서, cautionPoint는 조심할 쪽 재료(없으면 오늘 한 줄의 반대 모습)에서 쓴다. cautionPoint는 피할 모습을 그대로 쓰고 「~피하기」「~줄이기」처럼 할 일 꼴로 뒤집지 않는다.",
                "- 재료의 쉬운 뜻에 든 장면이 고민 분야와 다르면 그 성향만 가져와 고민 분야의 장면으로 쓴다. 다른 분야의 장면(돈 고민이 아닌데 장바구니·할인 문구 같은 것)을 가져오지 않는다.",
                "- [오늘 한 줄]의 문장을 근거 문장과 설명 문장에 그대로 옮기지 않는다. 같은 쪽의 뜻을 다른 말과 장면으로 쓴다.",
            ),
            reading.subList(effectLine + 1, effectLine + 6),
        )
        // 머리의 재료 설명은 사용자 메시지의 절 이름과 같다
        assertContains(reading.first(), "[오늘 한 줄]·[좋은 쪽 재료]·[조심할 쪽 재료]·[어느 쪽도 아닌 재료]")
    }

    @Test
    fun `다시 쓸 조각 블록은 까닭, 걸린 낱말, 빠진 낱말, 센 수와 허용 길이, 앞의 글을 JSON 한 줄로 싣는다`() {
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
        assertEquals(listOf("key", "reason", "prohibitedTerms", "missingTerms", "countedLength", "allowedLength", "previous"), item.propertyNames().toList())
        assertEquals("goodPoint", item["key"].asString())
        assertEquals("쓰지 않는 말이 들어 있었다", item["reason"].asString())
        assertEquals(listOf("기운"), item["prohibitedTerms"].values().map { it.asString() })
        assertEquals(0, item["missingTerms"].size())
        assertEquals(12, item["countedLength"].asInt())
        assertEquals("6–20", item["allowedLength"].asString())
        assertEquals(previous, item["previous"].asString())
        // 떨어진 글은 로그에 찍혀도 남지 않는다
        assertFalse("따옴표" in rejected.toString())
    }

    private fun tableRows(system: String): List<String> =
        system.substringAfter("| 쓰지 않는 말 | 대신 쓸 말 |\n|---|---|\n").substringBefore("\n\n").lines()
}
