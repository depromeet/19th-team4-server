package com.moun.app.api.saju.analysis.service

import com.moun.app.api.saju.analysis.dto.BasicCard
import com.moun.app.api.saju.analysis.dto.BasicTrait
import com.moun.app.api.saju.analysis.dto.CalculationResult
import com.moun.app.api.saju.analysis.dto.ChangeAspect
import com.moun.app.api.saju.analysis.dto.ConcernCard
import com.moun.app.api.saju.analysis.dto.ConcernQuarter
import com.moun.app.api.saju.analysis.dto.ConcernTiming
import com.moun.app.api.saju.analysis.dto.GemResult
import com.moun.app.api.saju.analysis.dto.HalfYearFlow
import com.moun.app.api.saju.analysis.dto.IncomingEnergy
import com.moun.app.api.saju.analysis.dto.InterpretationCards
import com.moun.app.api.saju.analysis.dto.LackingElementCard
import com.moun.app.api.saju.analysis.dto.LackingElementRemedy
import com.moun.app.api.saju.analysis.dto.MonthPeriod
import com.moun.app.api.saju.analysis.dto.PastYearCard
import com.moun.app.api.saju.analysis.dto.PillarsResult
import com.moun.app.api.saju.analysis.dto.SajuAnalysisResult
import com.moun.app.api.saju.analysis.dto.ScreenNotice
import com.moun.app.api.saju.analysis.dto.TargetYearCard
import com.moun.app.api.saju.analysis.dto.WishSuggestions
import com.moun.app.api.saju.analysis.dto.YearChange
import com.moun.app.api.saju.analysis.dto.YearFlowResult
import com.moun.app.api.saju.analysis.service.ScreenText.PLACEHOLDER
import com.moun.app.api.saju.analysis.service.ScreenText.firstLine
import com.moun.app.api.saju.analysis.service.ScreenText.fixed
import com.moun.app.api.saju.analysis.service.ScreenText.paragraph
import com.moun.app.api.saju.engine.EngineVocabulary
import com.moun.app.client.sajuontology.EngineOhaeng
import com.moun.app.client.sajuontology.EngineReport
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import kotlin.math.roundToInt

/**
 * 결과 리포트 원문으로 결과 화면([SajuAnalysisResult])을 짠다. 조회할 때마다 원문에서 다시 짜므로 옮기는 규칙을 고치면
 * 지난 결과에도 새 규칙이 보인다.
 *
 * - 라벨과 고정 안내 글은 프론트가 가지고, 엔진에서는 사람마다 다른 글과 값만 옮긴다.
 * - 글 칸을 정하지 못했으면 보류 표시, 배열 칸은 계약의 길이를 지키고 빈 자리를 보류 표시로 채운다.
 * - 원격 웹이 그리는 숫자 칸([missingRequired])이 비면 결과를 쓰지 않는다. 분석은 완료 전에 이 검사를 거친다.
 *
 * @param pillars 서버 규칙으로 계산한 기둥. 엔진은 기둥을 주지 않는다
 * @param address 엔진 문장의 호칭 자리표를 채울 말. 저장한 원문에는 이름이 없다
 * @param storedWishes 분석 때 저장한 추천 소원 글. 있으면 원문의 문장보다 먼저다
 */
class ReportScreen(
    private val report: EngineReport,
    private val pillars: PillarsResult,
    private val pillarEngine: String,
    private val targetYear: Int,
    private val address: String,
    private val storedWishes: List<String>? = null,
) {
    private val sentences = report.sentences
    private val notices = mutableListOf<ScreenNotice>()
    private val target: YearNumbers
    private val past: YearNumbers
    private val lackingElement: FiveElement? = EngineVocabulary.element(report.hero?.energyToFill)
    private val fiveElements: Map<FiveElement, Int?>

    init {
        onHoldNotices()
        threePillarNotices()
        target = targetNumbers()
        past = pastNumbers()
        val counts = report.lackingEnergy?.distribution.orEmpty()
            .mapNotNull { count -> EngineVocabulary.element(count.ohaeng)?.let { it to count.count } }.toMap()
        fiveElements = FiveElement.entries.associateWith { counts[it] }
    }

    /** 비어 있으면 분석을 실패로 닫아야 하는 숫자 칸의 API 경로 */
    fun missingRequired(): List<String> = buildList {
        if (lackingElement == null) add("calculation.lackingElement")
        if (fiveElements.values.any { it == null }) add("calculation.fiveElements")
        if (target.flowScore == null) add("calculation.targetYear.flowScore")
        if (past.monthlyScores.size != MONTHS || past.monthlyScores.any { it == null }) add("calculation.pastYear.monthlyScores")
        if (target.monthlyScores.size != MONTHS || target.monthlyScores.any { it == null }) add("calculation.targetYear.monthlyScores")
        if (target.quarterScores.size != QUARTERS || target.quarterScores.any { it == null }) add("calculation.targetYear.quarterScores")
        if (target.bestMonth == null) add("calculation.targetYear.bestMonth")
        if (target.bestPeriod == null) add("calculation.targetYear.bestPeriod")
        if (past.lowestMonth == null) add("calculation.pastYear.lowestMonth")
        if (past.lowestPeriod == null) add("calculation.pastYear.lowestPeriod")
        if (past.bestPeriod == null) add("calculation.pastYear.bestPeriod")
    }

    /** 분석 때 저장할 추천 소원 글. 호칭은 채우지 않는다(이름을 저장하지 않는다) */
    fun recommendedWishTexts(): List<String> = report.recommendedWishes.sortedBy { it.displayOrder }
        .mapNotNull { wish -> sentences.byKey(wish.key)?.text }

    fun result(): SajuAnalysisResult {
        val missing = missingRequired()
        check(missing.isEmpty()) { "결과 화면의 필수 숫자 칸이 비어 있습니다: $missing" }
        return SajuAnalysisResult(
            calculation = calculation(),
            gem = gem(),
            cards = InterpretationCards(pastYearCard(), basicCard(), targetYearCard(), concernCard(), lackingElementCard()),
            wishSuggestions = WishSuggestions((storedWishes ?: recommendedWishTexts()).mapNotNull { fill(it) }, emptyList()),
            notices = notices.toList(),
        )
    }

    // ── 계산 값 ──

    private fun calculation() = CalculationResult(
        engines = mapOf("pillars" to pillarEngine, "flow" to report.version.question),
        pillars = pillars,
        dayMaster = pillars.day.stem,
        fiveElements = fiveElements.mapValues { it.value!! },
        lackingElement = lackingElement!!,
        pastYear = past.toResult(),
        targetYear = target.toResult(),
    )

    private fun targetNumbers(): YearNumbers {
        val year = report.thisYear
        val bars = bars(year)
        val good = report.hero?.goodMonth
        val bestMonth = when {
            // 엔진이 보류했으면 화면이 비지 않게 막대로 고른다
            good == null -> highest(bars)
            good.months.isEmpty() -> highest(bars).also { notices += ScreenNotice("calculation.targetYear.bestMonth", NO_GOOD_MONTH) }
            else -> good.representativeMonth ?: good.months.first()
        }
        val quarters = List(QUARTERS) { i ->
            report.concern?.periods?.getOrNull(i)?.average?.roundToInt()
        }
        val complete = quarters.all { it != null }
        return YearNumbers(
            year = year?.year ?: targetYear,
            flowScore = report.hero?.flowScore,
            monthlyScores = bars,
            bestMonth = bestMonth,
            lowestMonth = year?.lowMonth?.let { it.representativeMonth ?: it.months.firstOrNull() } ?: lowest(bars),
            quarterScores = quarters,
            bestPeriod = if (complete) MonthPeriod.quarter(quarters.indexOf(quarters.maxOf { it!! })) else null,
            lowestPeriod = if (complete) MonthPeriod.quarter(quarters.indexOf(quarters.minOf { it!! })) else null,
        )
    }

    private fun pastNumbers(): YearNumbers {
        val year = report.lastYear
        val bars = bars(year)
        val low = year?.lowMonth
        val lowestMonth = when {
            low == null -> lowest(bars)
            low.months.isEmpty() -> lowest(bars).also { notices += ScreenNotice("calculation.pastYear.lowestMonth", NO_LOW_MONTH) }
            else -> low.representativeMonth ?: low.months.first()
        }
        return YearNumbers(
            year = year?.year ?: (targetYear - 1),
            // 화면이 읽지 않아 엔진의 지난해 흐름 점수를 옮기지 않는다
            flowScore = null,
            monthlyScores = bars,
            bestMonth = highest(bars),
            lowestMonth = lowestMonth,
            quarterScores = bars.chunked(3).map { chunk -> if (chunk.any { it == null }) null else chunk.map { it!! }.average().roundToInt() },
            bestPeriod = period(year?.respitePeriod?.months, bars, highest = true) ?: highest(bars)?.let { MonthPeriod(it, it) },
            lowestPeriod = period(year?.heavyPeriod?.months, bars, highest = false) ?: lowestMonth?.let { MonthPeriod(it, it) },
        )
    }

    private fun bars(year: EngineReport.ReportYear?): List<Int?> =
        (1..MONTHS).map { month -> year?.monthBars?.firstOrNull { it.month == month }?.barHeight }

    // ── 첫 화면 ──

    private fun gem(): GemResult? {
        report.hero?.gemstone ?: return null
        val modifier = text("hero.gemstone.modifier.sipsin") ?: text("hero.gemstone.modifier.ilgan") ?: return null
        val stone = text("hero.gemstone.stone") ?: return null
        return GemResult("$modifier $stone", paragraph(texts("hero.headline")))
    }

    // ── 카드 ──

    private fun pastYearCard() = PastYearCard(
        title = lines("last_year.introduction", separator = "\n"),
        description = paragraph(texts("last_year.text")),
        lowestMonthNote = text("last_year.low_month.headline") ?: text("last_year.low_month.mild_headline") ?: PLACEHOLDER,
        energyTitle = text("last_year.incoming_energy.headline") ?: PLACEHOLDER,
        incomingEnergy = IncomingEnergy(
            name = energyName("last_year", report.lastYear?.seunStemOhaeng),
            description = firstLine(texts("last_year.incoming_energy.description")) ?: PLACEHOLDER,
        ),
    )

    private fun basicCard(): BasicCard {
        val dispositions = report.innateSelf?.dispositions.orEmpty().take(TRAITS)
        val traits = dispositions.map { disposition ->
            val line = disposition.line
            val text = sentences.of("innate_self.dispositions.$line")
                .firstOrNull { it.selectedBy["sipsin"] == disposition.sipsin }?.let { fill(it.text) }
            BasicTrait(text ?: PLACEHOLDER, line == WEAKNESS)
        }
        val padded = traits + (traits.size until TRAITS).map { BasicTrait(PLACEHOLDER, it == TRAITS - 1) }
        val metaphors = ordered("innate_self.core_energy.metaphor", 3)
        val hasWeakness = dispositions.any { it.line == WEAKNESS }
        return BasicCard(
            title = text("innate_self.introduction") ?: PLACEHOLDER,
            personality = paragraph(texts("innate_self.core_energy.description")),
            traits = padded,
            traitsConclusion = joined(ordered("innate_self.closing", 2)) ?: PLACEHOLDER,
            dayMasterName = text("innate_self.core_energy.name") ?: PLACEHOLDER,
            // 첫째와 둘째 줄이 모두 있어야 싣고, 셋째 줄은 엔진이 보냈을 때만 잇는다
            dayMasterDescription = if (metaphors.take(2).all { it != null }) paragraph(metaphors) else PLACEHOLDER,
            strengths = fixed(texts("innate_self.chip.strong"), CHIPS),
            weaknesses = fixed(texts("innate_self.chip.weak"), CHIPS),
            impression = paragraph(texts("innate_self.others_view")),
            impressionNote = text("innate_self.others_view_note") ?: PLACEHOLDER,
            strength = paragraph(texts("innate_self.dispositions.strength")),
            challenge = when {
                hasWeakness -> paragraph(texts("innate_self.dispositions.weakness"))
                onHold("innate_self.dispositions") -> PLACEHOLDER
                else -> NO_WEAKNESS
            },
            weakness = if (hasWeakness) paragraph(texts("innate_self.closing")) else "",
        )
    }

    private fun targetYearCard(): TargetYearCard {
        val flow = text("this_year.changes.flow")
        val flowParts = flow?.split(ARROW)?.map { it.trim() }?.takeIf { parts -> parts.size == 2 && parts.all { it.isNotEmpty() } }
        val people = tensed("this_year.changes.people")
        val mind = tensed("this_year.changes.mind")
        // 마음 문장이 없는 예전 응답은 기운 문장으로 갈음한다
        val mindLine = arrowLine(mind) ?: arrowLine(tensed("this_year.changes.energy"))
        val firstHalf = half("sang")
        val secondHalf = half("ha")
        return TargetYearCard(
            summary = paragraph(texts("this_year.headline")),
            incomingEnergy = IncomingEnergy(
                name = energyName("this_year", report.thisYear?.seunStemOhaeng),
                description = joined(incomingStory("this_year")) ?: PLACEHOLDER,
            ),
            firstHalf = firstHalf.description,
            secondHalf = secondHalf.description,
            firstHalfFlow = firstHalf,
            secondHalfFlow = secondHalf,
            changes = listOf(
                YearChange(ChangeAspect.FLOW, flowParts?.get(0) ?: PLACEHOLDER, flowParts?.get(1) ?: PLACEHOLDER),
                YearChange(ChangeAspect.PEOPLE, people.first ?: PLACEHOLDER, people.second ?: PLACEHOLDER),
                YearChange(ChangeAspect.MIND, mind.first ?: PLACEHOLDER, mind.second ?: PLACEHOLDER),
            ),
            changeFromPastYear = paragraph(listOf(flow, mindLine, text("this_year.changes.timing"))),
            description = paragraph(texts("this_year.incoming_energy.description")),
            motto = lines("this_year.throughline", separator = "\n"),
        )
    }

    private fun concernCard(): ConcernCard {
        val concern = report.concern
        val id = concern?.id
        val health = id == HEALTH
        val quarters = List(QUARTERS) { i ->
            val period = concern?.periods?.getOrNull(i)
            ConcernQuarter(period?.label?.label ?: PLACEHOLDER, guidance(id, period))
        }
        val titleLines = when {
            id == null -> emptyList()
            health -> prefixed("concern.health.introduction")
            else -> texts("concern.$id.introduction")
        }
        val overview = when {
            id == null -> emptyList()
            health -> texts("concern.health.metaphor") + prefixed("concern.health.text")
            else -> texts("concern.$id.metaphor")
        }
        val pursue = picks(id, concern?.goodFor, "good_for")
        val avoid = picks(id, concern?.carefulWith, "careful_with")
        return ConcernCard(
            title = titleLines.joinToString(" ").ifEmpty { PLACEHOLDER },
            overview = paragraph(overview),
            quarters = quarters,
            quarterlyGuidance = quarters.map { it.guidance },
            pursue = paragraph(pursue),
            avoid = paragraph(avoid),
            pursueItems = fixed(pursue, PICKS),
            avoidItems = fixed(avoid, PICKS),
            timing = concernTiming(),
        )
    }

    /**
     * 분야의 때 타일. 엔진이 고른 달을 이어진 구간으로 나눠 모두 싣는다. 추천 소원 같은 글이 같은 때를 「1월·8–9월」처럼
     * 적으므로 타일도 같은 달을 보여야 한다. 엔진이 보류했으면 이름도 보류 표시이고, 때가 없는 해는 엔진이 정한 이름만 있다.
     */
    private fun concernTiming(): ConcernTiming {
        val timing = report.hero?.concernTiming ?: return ConcernTiming(PLACEHOLDER, emptyList())
        return ConcernTiming(timing.label ?: PLACEHOLDER, runs(timing.months.months).map { MonthPeriod(it.first(), it.last()) })
    }

    private fun lackingElementCard(): LackingElementCard {
        val text = texts("lacking_energy.text")
        val proneTo = texts("lacking_energy.prone_to")
        val color = text("lacking_energy.how_to_fill.color")
        val time = text("lacking_energy.how_to_fill.time")
        val action = text("lacking_energy.how_to_fill.concern_action")
        return LackingElementCard(
            meaning = firstLine(text) ?: PLACEHOLDER,
            effects = fixed(proneTo, EFFECTS),
            remedy = LackingElementRemedy(color ?: PLACEHOLDER, time ?: PLACEHOLDER, action ?: PLACEHOLDER),
            effect = paragraph(text + proneTo),
            action = paragraph(texts("lacking_energy.practice") + listOf(color?.let { "색 · $it" }, time?.let { "시간 · $it" }, action)),
        )
    }

    // ── 고르는 규칙 ──

    /**
     * 분기 안내. 분기 형태(`label.id`의 끝 낱말)와 강조 여부가 `selected_by`와 맞는 문장을 고른다.
     * 강조 문장은 열리는 분기와 신중한 분기가 강조됐을 때만 쓴다. 건강 분야는 형태마다 고르는 문장 자리가 다르다.
     */
    private fun guidance(concern: String?, period: EngineReport.Period?): String {
        val kind = period?.label?.localName ?: return PLACEHOLDER
        if (concern == null) return PLACEHOLDER
        val lines = if (concern == HEALTH) {
            val highlighted = if (period.highlighted) HIGHLIGHTED else GENERAL
            val fields = when (kind) {
                "opening" -> listOf("opening", "rhythm")
                "breathing-space" -> listOf("breathing_space") + if (period.highlighted) listOf("body_tendency") else emptyList()
                else -> listOf("common")
            }
            fields.map { field ->
                sentences.of("concern.health.periods.$field").firstOrNull { sentence ->
                    sentence.selectedBy["highlighted"].let { it == null || it == highlighted } &&
                        sentence.selectedBy["periods"].let { it == null || it == kind }
                }?.let { fill(it.text) }
            }
        } else {
            val highlighted = if (period.highlighted && kind in HIGHLIGHT_KINDS) HIGHLIGHTED else GENERAL
            sentences.of("concern.$concern.periods.headline")
                .filter { it.selectedBy["periods"] == kind && it.selectedBy["highlighted"] == highlighted }
                .map { fill(it.text) }
        }
        return paragraph(lines)
    }

    /** 좋은 것, 조심할 것. 옵션을 켠 응답은 엔진이 고른 키 차례, 끈 응답은 분야 문장의 응답 차례다 */
    private fun picks(concern: String?, keyed: List<EngineReport.KeyedSentence>?, name: String): List<String> {
        concern ?: return emptyList()
        if (keyed != null) return keyed.sortedBy { it.displayOrder }.mapNotNull { sentences.byKey(it.key)?.let { s -> fill(s.text) } }
        return prefixed("concern.$concern.$name")
    }

    private fun half(name: String): HalfYearFlow = HalfYearFlow(
        title = report.thisYear?.halves?.firstOrNull { it.half == name }?.kind?.label ?: PLACEHOLDER,
        description = sentences.of("this_year.halves.text").firstOrNull { it.selectedBy["halves"] == name }?.let { fill(it.text) } ?: PLACEHOLDER,
    )

    /** 지난해(`last-year`)와 볼 해(`this-year`) 문장 */
    private fun tensed(field: String): Pair<String?, String?> {
        val all = sentences.of(field)
        fun pick(tense: String) = all.firstOrNull { it.selectedBy["tense"] == tense }?.let { fill(it.text) }
        return pick("last-year") to pick("this-year")
    }

    private fun arrowLine(pair: Pair<String?, String?>): String? {
        val (from, to) = pair
        return if (from != null && to != null) "$from $ARROW $to" else null
    }

    /** 들어온 기운 이름. 이름 문장이 없는 예전 응답은 꾸밈말 뒤에 그해 천간 오행의 이름을 붙인다 */
    private fun energyName(year: String, ohaeng: EngineOhaeng?): String {
        text("$year.incoming_energy.name")?.let { return it }
        val modifier = text("$year.incoming_energy.modifier") ?: return PLACEHOLDER
        val element = EngineVocabulary.element(ohaeng)?.let(ELEMENT_NAMES::get) ?: return PLACEHOLDER
        return "$modifier ${element}의 기운"
    }

    /**
     * 들어오는 기운 이야기. 도착, 만남, 그래서 세 문장을 차례대로 잇는다. 만남과 그래서는 일간과 그해 천간이 합할 때 오는
     * 합 문장이 있으면 그 문장을 쓴다. 세 문장 가운데 하나라도 없으면 일상 장면 한 문장(`interaction`)만 쓴다.
     */
    private fun incomingStory(year: String): List<String> {
        val field = "$year.incoming_energy"
        val arrival = text("$field.arrival")
        val meeting = text("$field.meeting_hap") ?: text("$field.meeting")
        val outcome = text("$field.outcome_hap") ?: text("$field.outcome")
        if (arrival != null && meeting != null && outcome != null) return listOf(arrival, meeting, outcome)
        return listOfNotNull(text("$field.interaction"))
    }

    /** 한 문장이면 그대로, 여러 문장이면 한 문단으로 잇는다. 문장이 없으면 null이다 */
    private fun joined(lines: List<String?>): String? {
        val kept = lines.filterNotNull()
        return when (kept.size) {
            0 -> null
            1 -> kept.single()
            else -> paragraph(kept)
        }
    }

    /** ordinal(one, two …) 차례의 문장. 없는 자리는 null이다 */
    private fun ordered(field: String, size: Int): List<String?> {
        val all = sentences.of(field)
        val byOrdinal = all.any { "ordinal" in it.selectedBy }
        return ORDINALS.take(size).mapIndexed { i, ordinal ->
            (if (byOrdinal) all.firstOrNull { it.selectedBy["ordinal"] == ordinal } else all.getOrNull(i))?.let { fill(it.text) }
        }
    }

    /** 한 문장을 그대로 옮기는 칸. 보류면 보류 표시, 문장이 없으면 빈 글이다 */
    private fun lines(field: String, separator: String): String {
        val lines = texts(field)
        if (lines.isNotEmpty()) return lines.joinToString(separator)
        return if (onHold(field)) PLACEHOLDER else ""
    }

    // ── 알림 ──

    /** 보류 까닭마다 한 줄. 모르는 까닭은 사실이 모자란 것으로 모은다 */
    private fun onHoldNotices() {
        report.onHold.flatMap { it.reasons }
            .map { reason -> ON_HOLD_SUMMARY[reason] ?: ON_HOLD_SUMMARY.getValue(MISSING_FACT) }
            .distinct()
            .forEach { notices += ScreenNotice(ON_HOLD, it) }
    }

    /** 시각을 몰라 여섯 글자로 본 알림. 문장마다 결과 화면의 자리가 정해져 있다 */
    private fun threePillarNotices() {
        report.notices.flatMap { it.sentences }.distinct().forEach { key ->
            val target = NOTICE_TARGETS[key] ?: return@forEach
            sentences.byKey(key)?.let { fill(it.text) }?.let { notices += ScreenNotice(target, it) }
        }
    }

    // ── 문장 읽기 ──

    private fun texts(field: String): List<String> = sentences.of(field).mapNotNull { fill(it.text) }

    private fun text(field: String): String? = texts(field).firstOrNull()

    /** 이 자리와 그 아래 자리(예: `concern.health.text.fact`)의 문장을 응답 차례대로 */
    private fun prefixed(prefix: String): List<String> = sentences.all
        .filter { it.field == prefix || it.field.startsWith("$prefix.") }
        .mapNotNull { fill(it.text) }

    private fun onHold(field: String): Boolean = report.onHold.any { field == it.field || field.startsWith("${it.field}.") }

    private fun fill(text: String?): String? = FormOfAddress.fill(text, address)

    private class YearNumbers(
        val year: Int,
        val flowScore: Int?,
        val monthlyScores: List<Int?>,
        val bestMonth: Int?,
        val lowestMonth: Int?,
        val quarterScores: List<Int?>,
        val bestPeriod: MonthPeriod?,
        val lowestPeriod: MonthPeriod?,
    ) {
        fun toResult() = YearFlowResult(
            year = year,
            flowScore = flowScore,
            monthlyScores = monthlyScores.map { it!! },
            bestMonth = bestMonth!!,
            lowestMonth = lowestMonth!!,
            quarterScores = quarterScores.map { it!! },
            bestPeriod = bestPeriod!!,
            lowestPeriod = lowestPeriod!!,
        )
    }

    companion object {
        const val PILLAR_ENGINE = "rule:v1"

        private const val MONTHS = 12
        private const val QUARTERS = 4
        private const val TRAITS = 3
        private const val CHIPS = 3
        private const val PICKS = 3
        private const val EFFECTS = 3
        private const val ARROW = "→"
        private const val HEALTH = "health"
        private const val WEAKNESS = "weakness"
        private const val HIGHLIGHTED = "highlighted"
        private const val GENERAL = "general"
        private const val ON_HOLD = "on_hold"
        private const val MISSING_FACT = "missing_fact"
        private val HIGHLIGHT_KINDS = setOf("opening", "cautious")
        private val ORDINALS = listOf("one", "two", "three")

        private const val NO_GOOD_MONTH = "기준 넘는 달이 없어요"
        private const val NO_LOW_MONTH = "기준 아래로 내려간 달은 없었어요"
        private const val NO_WEAKNESS = "타고난 성향만 보면 따로 짚을 만큼 아쉬운 쪽은 없어요."

        private val ELEMENT_NAMES = mapOf(
            FiveElement.WOOD to "나무",
            FiveElement.FIRE to "불",
            FiveElement.EARTH to "흙",
            FiveElement.METAL to "쇠",
            FiveElement.WATER to "물",
        )

        /** 시각을 모를 때 엔진이 내는 알림 문장과 결과 화면의 자리 */
        private val NOTICE_TARGETS = mapOf(
            "notice.may_change" to "hero",
            "notice.six_characters.bars" to "calculation.fiveElements",
        )

        /** 보류 까닭의 화면 글(screen.on_hold_summary.<까닭>). 결과 화면 하나에 까닭마다 한 줄만 싣는다 */
        private val ON_HOLD_SUMMARY = mapOf(
            "time_unknown" to "태어난 시간을 몰라 정하기 어려운 칸은 비워 뒀어요.",
            "time_sijin" to "태어난 시각을 두 시간 단위로만 알아 정하기 어려운 칸은 비워 뒀어요.",
            "time_ambiguous" to "태어난 시각이 둘로 읽히는 때라 정하기 어려운 칸은 비워 뒀어요.",
            "boundary_jeolip" to "태어난 날에 절기가 바뀌어 정하기 어려운 칸은 비워 뒀어요.",
            "boundary_jasi" to "날짜가 바뀌는 시각에 태어나 정하기 어려운 칸은 비워 뒀어요.",
            "leap_unknown" to "윤달인지 알 수 없어 정하기 어려운 칸은 비워 뒀어요.",
            "no-eokbu" to "기운이 한쪽으로 크게 쏠려 이 앱의 기준으로 비워 둔 칸이 있어요.",
            "no-less-favorable-ohaeng" to "덜 좋게 작용하는 기운이 따로 없어 비워 둔 칸이 있어요.",
            MISSING_FACT to "풀이에 꼭 필요한 값이 빠져 있는 곳이 있어요. 정하기 어려운 칸은 비워 뒀어요.",
        )

        private fun highest(values: List<Int?>): Int? =
            values.takeIf { list -> list.all { it != null } }?.let { list -> list.indexOf(list.maxOf { it!! }) + 1 }

        private fun lowest(values: List<Int?>): Int? =
            values.takeIf { list -> list.all { it != null } }?.let { list -> list.indexOf(list.minOf { it!! }) + 1 }

        /**
         * 엔진 시기 창의 달을 시기로. 달이 이어지면 첫 달과 끝 달이고, 이어지지 않으면 그 달들 가운데 막대가 가장 높거나
         * 낮은 달(같으면 이른 달)을 품은 이어진 구간이다.
         */
        private fun period(months: List<Int>?, bars: List<Int?>, highest: Boolean): MonthPeriod? {
            val runs = runs(months)
            if (runs.isEmpty()) return null
            if (runs.size == 1) return MonthPeriod(runs.single().first(), runs.single().last())
            val sorted = runs.flatten()
            val heights = sorted.associateWith { bars[it - 1] ?: return null }
            val pick = if (highest) sorted.maxBy { heights.getValue(it) } else sorted.minBy { heights.getValue(it) }
            val run = runs.first { pick in it }
            return MonthPeriod(run.first(), run.last())
        }

        /** 달을 이어진 구간으로 나눈다 */
        private fun runs(months: List<Int>?): List<List<Int>> {
            val sorted = months.orEmpty().filter { it in 1..MONTHS }.distinct().sorted()
            if (sorted.isEmpty()) return emptyList()
            val runs = mutableListOf(mutableListOf(sorted.first()))
            sorted.drop(1).forEach { month -> if (month == runs.last().last() + 1) runs.last() += month else runs += mutableListOf(month) }
            return runs
        }
    }
}
