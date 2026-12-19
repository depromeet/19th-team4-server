package com.moun.app.api.saju.analysis.service

import com.moun.app.api.saju.analysis.dto.ChangeAspect
import com.moun.app.api.saju.analysis.dto.ConcernTiming
import com.moun.app.api.saju.analysis.dto.MonthPeriod
import com.moun.app.api.saju.analysis.dto.PillarResult
import com.moun.app.api.saju.analysis.dto.PillarsResult
import com.moun.app.api.saju.analysis.dto.SajuAnalysisResult
import com.moun.app.api.saju.analysis.dto.ScreenNotice
import com.moun.app.api.saju.analysis.service.ScreenText.PLACEHOLDER
import com.moun.app.client.sajuontology.EngineReport
import com.moun.app.client.sajuontology.FakeEngine
import com.moun.app.domain.saju.calculation.ganji.EarthlyBranch
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import com.moun.app.domain.saju.calculation.ganji.HeavenlyStem
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.ArrayNode
import tools.jackson.databind.node.ObjectNode
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 엔진 계약 예시 응답으로 결과 화면을 짜 본다 */
class ReportScreenTest {
    private val pillars = PillarsResult(
        PillarResult(HeavenlyStem.BYEONG, EarthlyBranch.JIN),
        PillarResult(HeavenlyStem.GI, EarthlyBranch.CHUK),
        PillarResult(HeavenlyStem.BYEONG, EarthlyBranch.O),
        PillarResult(HeavenlyStem.BYEONG, EarthlyBranch.SIN),
    )

    @Test
    fun `시각을 아는 직업 분야 리포트를 결과 화면으로 옮긴다`() {
        val result = screen("saju-report-career.json")

        val calculation = result.calculation
        assertEquals(mapOf("pillars" to "rule:v1", "flow" to "saju.report@2.3.0"), calculation.engines)
        assertEquals(HeavenlyStem.BYEONG, calculation.dayMaster)
        assertEquals(FiveElement.WATER, calculation.lackingElement)
        assertEquals(mapOf(FiveElement.WOOD to 3, FiveElement.FIRE to 2, FiveElement.EARTH to 2, FiveElement.METAL to 1, FiveElement.WATER to 0), calculation.fiveElements)
        with(calculation.targetYear) {
            assertEquals(2027, year)
            assertEquals(76, flowScore)
            assertEquals(listOf(85, 61, 61, 54, 19, 11, 46, 85, 85, 81, 81, 100), monthlyScores)
            assertEquals(12, bestMonth)
            assertEquals(6, lowestMonth)
            assertEquals(listOf(69, 28, 72, 87), quarterScores)
            assertEquals(MonthPeriod(10, 12), bestPeriod)
            assertEquals(MonthPeriod(4, 6), lowestPeriod)
        }
        with(calculation.pastYear) {
            assertEquals(2026, year)
            assertNull(flowScore)
            assertEquals(1, bestMonth)
            assertEquals(6, lowestMonth)
            assertEquals(listOf(64, 57, 47, 89), quarterScores)
            // 지난해 시기는 엔진의 숨 돌린 때와 버거웠던 때다
            assertEquals(MonthPeriod(4, 5), bestPeriod)
            assertEquals(MonthPeriod(8, 9), lowestPeriod)
        }

        assertEquals("익숙한 틀을 깨는 불의 돌", result.gem?.title)
        assertEquals("혼자 맡을 일과 함께 나눌 일이 번갈아 생겨요.", result.gem?.summary)

        val cards = checkNotNull(result.cards)
        assertEquals("2026년, 많이 버거웠죠", cards.pastYear.title)
        assertEquals("자기 뜻대로 하게 하는 불의 기운", cards.pastYear.incomingEnergy.name)
        assertEquals("하늘님은 꺼지지 않는 불 기운을 타고나서 더 그랬을 거예요", cards.basic.title)
        assertEquals(listOf(false, false, true), cards.basic.traits.map { it.isCore })
        assertEquals("의견이 엇갈리면 주장을 굽히지 않을 때가 많아요", cards.basic.traits[2].text)
        assertEquals("그래서 2026년이 유독 버거웠을 거예요", cards.basic.traitsConclusion)
        assertEquals("한낮의 뜨거운 태양, 병화", cards.basic.dayMasterName)
        assertEquals(listOf("신선한 발상", "귀 기울여 듣기", "예리한 관찰력"), cards.basic.strengths)
        assertEquals("회의에서 아무도 못 본 빈틈을 짚는 사람.", cards.basic.impression)
        assertEquals("그래서 하늘님이 참고 넘긴 이야기가 더 많다는 걸, 주변은 잘 몰라요", cards.basic.impressionNote)
        assertEquals("의견이 엇갈리면 주장을 굽히지 않을 때가 많아요.", cards.basic.challenge)

        val target = cards.targetYear
        assertEquals("고르게 흘러요", target.firstHalfFlow.title)
        assertEquals("열리고 움직여요", target.secondHalfFlow.title)
        // 옛 이름은 설명 글만 담은 문자열이다
        assertEquals(target.firstHalfFlow.description, target.firstHalf)
        assertEquals(target.secondHalfFlow.description, target.secondHalf)
        assertEquals(ChangeAspect.entries, target.changes.map { it.aspect })
        assertEquals("눌려 있던" to "출렁이는", target.changes[0].from to target.changes[0].to)
        assertEquals(
            "눌려 있던 → 출렁이는, 고집만 부리던 → 충동이 앞서는. 일이 가장 활발한 달이 1월·4월에서 12월로 바뀌어요.",
            target.changeFromPastYear,
        )

        val concern = cards.concern
        assertEquals(listOf("열리는 시기", "숨 고르는 시기", "가벼운 시기", "열리는 시기"), concern.quarters.map { it.name })
        // 강조된 열리는 분기만 강조 문장을 쓴다
        assertEquals("막혀 있던 업무나 공부가 차례대로 풀리기 쉬워요.", concern.quarters[0].guidance)
        assertEquals("원하던 과제나 역할을 맡아 실력을 보여 주기 알맞아요.", concern.quarters[3].guidance)
        assertEquals(concern.quarters.map { it.guidance }, concern.quarterlyGuidance)
        assertEquals(3, concern.pursueItems.size)
        assertEquals("6월에 하던 일을 충동적으로 그만두기", concern.avoidItems[2])
        // 옛 이름은 세 항목을 한 문단으로 이은 글이다
        assertEquals(ScreenText.paragraph(concern.avoidItems), concern.avoid)
        // 첫 화면 셋째 타일은 분기 평균이 아니라 엔진이 고른 분야의 때다
        assertEquals(ConcernTiming("취업운이 열리는 때", listOf(MonthPeriod(11, 12))), concern.timing)

        val lacking = cards.lackingElement
        assertEquals("물은 막힌 일을 다른 방식으로 풀어 가는 기운이에요", lacking.meaning)
        assertEquals("검은색, 남색", lacking.remedy.color)
        assertEquals(3, lacking.effects.size)

        assertEquals(listOf("가고 싶은 회사에 들어가기", "11–12월에 원서 넣기", "벅찬 일은 주변에 도움 청하기"), result.wishSuggestions?.main)
        assertEquals(emptyList(), result.wishSuggestions?.more)
        assertEquals(emptyList(), result.notices)
        assertFalse(FormOfAddress.PLACEHOLDER in json(result))
    }

    @Test
    fun `분기 평균은 반올림하고 지난해 버거웠던 한 달은 그 달 하나의 시기다`() {
        val calculation = screen("saju-report.json").calculation

        assertEquals(listOf(39, 64, 86, 54), calculation.targetYear.quarterScores)
        assertEquals(MonthPeriod(7, 9), calculation.targetYear.bestPeriod)
        assertEquals(MonthPeriod(1, 3), calculation.targetYear.lowestPeriod)
        assertEquals(6, calculation.targetYear.bestMonth)
        assertEquals(MonthPeriod(7, 7), calculation.pastYear.lowestPeriod)
        assertEquals(MonthPeriod(8, 9), calculation.pastYear.bestPeriod)
    }

    @Test
    fun `시각을 모르는 건강 분야 리포트는 여섯 글자 알림을 정해진 자리에 싣는다`() {
        val result = screen("saju-report-time-unknown.json")

        assertEquals(6, result.calculation.fiveElements.values.sum())
        assertEquals(
            listOf(
                ScreenNotice("hero", "시간을 함께 입력하면 풀이가 달라지기도 해요."),
                ScreenNotice("calculation.fiveElements", "태어난 시간의 두 글자가 빠져 여섯 글자만 셌어요."),
            ),
            result.notices,
        )
        val concern = checkNotNull(result.cards).concern
        assertEquals("하늘님은 지치면 코와 목부터 마르기 쉬워요", concern.title)
        assertTrue(concern.overview.startsWith("덜 좋게 작용하는 기운은 쇠가 제일 많고 여섯 글자에 3개 있어요."))
        // 건강은 분기 형태마다 고르는 문장 자리가 다르다
        assertEquals("지금 해 오던 일과를 꾸준히 이어 가기에 알맞아요.", concern.quarters[0].guidance)
        assertEquals("먼저 해 본 사람의 이야기를 듣고 정리하기 수월해요. 할 일이 많아도 중간중간 쉬어 가기 수월해요.", concern.quarters[1].guidance)
        assertEquals("여러 일에 손대다 보면 제때 쉬지 못해요. 일이나 공부에 집중하면 자세가 구부정해져요.", concern.quarters[3].guidance)
        assertEquals("주 3회 운동 습관 자리 잡기", result.wishSuggestions?.main?.first())
    }

    @Test
    fun `절입을 묻는 리포트는 보류 칸을 보류 표시로 두고 까닭마다 알림 한 줄을 싣는다`() {
        val result = screen("saju-report-jeolip-question.json")

        // 좋은 달을 보류했으면 막대가 가장 높은 달이고 「없다」 알림은 없다
        assertEquals(7, result.calculation.targetYear.bestMonth)
        assertEquals(MonthPeriod(1, 1), result.calculation.pastYear.bestPeriod)
        assertEquals(ScreenNotice("on_hold", "태어난 날에 절기가 바뀌어 정하기 어려운 칸은 비워 뒀어요."), result.notices.first())
        assertEquals(3, result.notices.size)
        // 원석은 일간 수식어로 만든다
        assertEquals("조용히 곁을 지켜 주는 흙의 돌", result.gem?.title)

        val cards = checkNotNull(result.cards)
        assertEquals(List(3) { PLACEHOLDER }, cards.basic.traits.map { it.text })
        assertEquals(listOf(false, false, true), cards.basic.traits.map { it.isCore })
        assertEquals(List(3) { PLACEHOLDER }, cards.basic.strengths)
        assertEquals(PLACEHOLDER, cards.basic.impression)
        assertEquals(PLACEHOLDER, cards.basic.challenge)
        assertEquals("", cards.basic.weakness)
        assertEquals(PLACEHOLDER, cards.targetYear.summary)
        assertEquals("순조롭던 → 탄력 붙는, 차분히 익히던 → 깊이 파고드는.", cards.targetYear.changeFromPastYear)
        assertEquals("주변 사람의 말 때문에 상대를 쉽게 오해할 수 있어요.", cards.concern.quarters[0].guidance)
        assertEquals(List(3) { PLACEHOLDER }, cards.concern.pursueItems)
        assertEquals(PLACEHOLDER, cards.concern.pursue)
        assertEquals(listOf("2–3월에 사귈지 말지 성급하게 정하기", PLACEHOLDER, PLACEHOLDER), cards.concern.avoidItems)
    }

    @Test
    fun `좋은 달과 처진 달이 없으면 막대로 고르고 없다는 알림을 싣는다`() {
        val response = response("saju-report-career.json")
        val results = response["results"] as ObjectNode
        (results["hero"]["good_month"] as ObjectNode).apply { putArray("months"); putNull("representative_month") }
        (results["last_year"]["low_month"] as ObjectNode).apply { putArray("months"); putNull("representative_month") }

        val result = screen(response)

        assertEquals(12, result.calculation.targetYear.bestMonth)
        assertEquals(6, result.calculation.pastYear.lowestMonth)
        assertEquals(
            listOf(
                ScreenNotice("calculation.targetYear.bestMonth", "기준 넘는 달이 없어요"),
                ScreenNotice("calculation.pastYear.lowestMonth", "기준 아래로 내려간 달은 없었어요"),
            ),
            result.notices,
        )
    }

    @Test
    fun `분야의 때는 떨어진 달을 구간 둘로 싣고 때가 없으면 이름만, 보류면 보류 표시다`() {
        fun timing(edit: (ObjectNode) -> Unit): ConcernTiming {
            val response = response("saju-report-career.json")
            edit(response["results"]["hero"] as ObjectNode)
            return checkNotNull(screen(response).cards).concern.timing
        }

        val split = timing { hero ->
            (hero["concern_timing"] as ObjectNode).apply {
                putArray("months").add(1).add(8).add(9)
                putObject("representative_month").put("month", 1)
            }
        }
        val none = timing { hero ->
            (hero["concern_timing"] as ObjectNode).apply {
                putNull("kind")
                put("label", "고르게 흐르는 해")
                putArray("months")
                putNull("representative_month")
            }
        }
        val onHold = timing { hero -> hero.remove("concern_timing") }

        assertEquals(ConcernTiming("취업운이 열리는 때", listOf(MonthPeriod(1, 1), MonthPeriod(8, 9))), split)
        assertEquals(ConcernTiming("고르게 흐르는 해", emptyList()), none)
        assertEquals(ConcernTiming(PLACEHOLDER, emptyList()), onHold)
    }

    @Test
    fun `모르는 보류 까닭은 사실이 모자란 알림 하나로 모은다`() {
        val response = response("saju-report-career.json")
        val onHold = response["results"]["on_hold"] as ArrayNode
        onHold.addObject().put("field", "this_year.halves").put("partial", false).putArray("reasons").add("new_reason")
        onHold.addObject().put("field", "innate_self.closing").put("partial", false).putArray("reasons").add("other_reason")

        val result = screen(response)

        assertEquals(listOf(ScreenNotice("on_hold", "풀이에 꼭 필요한 값이 빠져 있는 곳이 있어요. 정하기 어려운 칸은 비워 뒀어요.")), result.notices)
    }

    @Test
    fun `비유는 두 줄이면 두 줄, 셋째 줄이 오면 세 줄을 한 문단으로 잇는다`() {
        val two = checkNotNull(screen("saju-report-career.json").cards).basic.dayMasterDescription
        val response = response("saju-report-career.json")
        sentence(response, "innate_self.core_energy.metaphor", "그래서 곁에 있으면 몸도 마음도 따뜻해져요", "ordinal" to "three")
        val three = checkNotNull(screen(response).cards).basic.dayMasterDescription

        assertEquals("구름 없는 하늘 한가운데 높이 뜬 태양이에요. 얼어 있던 서리와 눈을 금방 녹여 버려요.", two)
        assertEquals("$two 그래서 곁에 있으면 몸도 마음도 따뜻해져요.", three)
    }

    @Test
    fun `비유 둘째 줄이 없으면 셋째 줄이 와도 보류 표시다`() {
        val response = response("saju-report-career.json")
        removeSentences(response) { it["key"].asString() == "innate_self.core_energy.metaphor.byeong.two" }
        sentence(response, "innate_self.core_energy.metaphor", "셋째", "ordinal" to "three")

        assertEquals(PLACEHOLDER, checkNotNull(screen(response).cards).basic.dayMasterDescription)
    }

    @Test
    fun `들어오는 기운은 도착, 만남, 그래서 세 문장을 잇고 합 문장이 있으면 합 문장을 쓴다`() {
        fun story(edit: (ObjectNode) -> Unit): String {
            val response = response("saju-report-career.json")
            edit(response)
            return checkNotNull(screen(response).cards).targetYear.incomingEnergy.description
        }
        val full: (ObjectNode) -> Unit = { response ->
            sentence(response, "this_year.incoming_energy.arrival", "올해는 뜨거운 바람이 불어와요")
            sentence(response, "this_year.incoming_energy.meeting", "하늘님 곁에 같은 불이 하나 더 붙어요")
            sentence(response, "this_year.incoming_energy.outcome", "그래서 해 볼 일이 부쩍 늘어나요")
        }

        assertEquals(
            "올해는 뜨거운 바람이 불어와요. 하늘님 곁에 같은 불이 하나 더 붙어요. 그래서 해 볼 일이 부쩍 늘어나요.",
            story(full),
        )
        assertEquals(
            "올해는 뜨거운 바람이 불어와요. 둘이 손을 잡아요. 그래서 함께 움직이게 돼요.",
            story { response ->
                full(response)
                sentence(response, "this_year.incoming_energy.meeting_hap", "둘이 손을 잡아요")
                sentence(response, "this_year.incoming_energy.outcome_hap", "그래서 함께 움직이게 돼요")
            },
        )
        // 세 문장 가운데 하나라도 없으면 일상 장면 한 문장이다
        assertEquals(
            "또래 모임에서 목소리가 커져 주변이 한발 물러서게 돼요",
            story { response ->
                full(response)
                removeSentences(response) { it["field"].asString() == "this_year.incoming_energy.outcome" }
            },
        )
        assertEquals(
            PLACEHOLDER,
            story { response -> removeSentences(response) { it["field"].asString() == "this_year.incoming_energy.interaction" } },
        )
    }

    @Test
    fun `맺음 문장이 둘이면 한 문단으로 잇고 하나면 그대로 쓴다`() {
        val response = response("saju-report-career.json")
        removeSentences(response) { it["field"].asString() == "innate_self.closing" }
        // 엔진이 낸 차례와 상관없이 ordinal 차례로 잇는다
        sentence(response, "innate_self.closing", "그래도 그 덕에 버틴 날도 많았어요", "ordinal" to "two")
        sentence(response, "innate_self.closing", "그래서 2026년이 유독 버거웠을 거예요", "ordinal" to "one")

        val basic = checkNotNull(screen(response).cards).basic

        assertEquals("그래서 2026년이 유독 버거웠을 거예요. 그래도 그 덕에 버틴 날도 많았어요.", basic.traitsConclusion)
        assertEquals("그래서 2026년이 유독 버거웠을 거예요", checkNotNull(screen("saju-report-career.json").cards).basic.traitsConclusion)
    }

    @Test
    fun `필수 숫자 칸이 비면 결과를 쓰지 않는다`() {
        val response = response("saju-report-career.json")
        (response["results"]["lacking_energy"]["distribution"] as ArrayNode).remove(4)
        (response["results"]["hero"]["flow"] as ObjectNode).putNull("score")
        val screen = ReportScreen(EngineReport.parse(FakeEngine.mapper.writeValueAsString(response)), pillars, "rule:v1", 2027, "하늘님")

        assertEquals(listOf("calculation.fiveElements", "calculation.targetYear.flowScore"), screen.missingRequired())
        assertThrows<IllegalStateException> { screen.result() }
    }

    @Test
    fun `분석 때 저장한 소원 글이 원문 문장보다 먼저다`() {
        val report = EngineReport.parse(FakeEngine.response("saju-report-career.json"))

        val result = ReportScreen(report, pillars, "rule:v1", 2027, "하늘님", storedWishes = listOf("하나", "둘", "셋")).result()

        assertEquals(listOf("하나", "둘", "셋"), result.wishSuggestions?.main)
    }

    private fun screen(example: String): SajuAnalysisResult = screen(response(example))

    private fun screen(response: ObjectNode): SajuAnalysisResult =
        ReportScreen(EngineReport.parse(FakeEngine.mapper.writeValueAsString(response)), pillars, "rule:v1", 2027, "하늘님").result()

    private fun response(example: String): ObjectNode = FakeEngine.example(example)["response"] as ObjectNode

    private fun sentence(response: ObjectNode, field: String, text: String, vararg selectedBy: Pair<String, String>) {
        (response["results"]["sentences"] as ArrayNode).addObject().apply {
            put("field", field)
            put("key", "$field.test")
            putObject("selected_by").apply { selectedBy.forEach { (name, value) -> put(name, value) } }
            put("text", text)
        }
    }

    private fun removeSentences(response: ObjectNode, matches: (ObjectNode) -> Boolean) {
        val sentences = response["results"]["sentences"] as ArrayNode
        (sentences.size() - 1 downTo 0).filter { matches(sentences[it] as ObjectNode) }.forEach(sentences::remove)
    }

    private fun json(value: Any): String = JsonMapper.builder().build().writeValueAsString(value)
}
