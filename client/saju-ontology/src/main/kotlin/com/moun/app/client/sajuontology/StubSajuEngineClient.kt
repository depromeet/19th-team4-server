package com.moun.app.client.sajuontology

import com.moun.app.client.sajuontology.json.EngineJson
import com.moun.app.client.sajuontology.json.EngineRequestWriter
import tools.jackson.databind.node.ArrayNode
import tools.jackson.databind.node.ObjectNode
import java.security.MessageDigest
import java.util.Random
import kotlin.math.roundToInt

/**
 * 엔진을 부르지 않고 가짜 응답을 낸다. 로컬과 CI에서 쓰고 운영 프로필에서는 뜨지 않는다.
 *
 * - 같은 요청에는 늘 같은 응답이다. 점수, 기운, 결은 요청 값의 해시로 정한다.
 * - 일진은 날짜에서 60갑자의 차례로 구해 실제 달력과 같다.
 * - 문장과 재료의 글은 키를 드러내는 자리표 글(`[stub]`으로 시작)이고, 추천 소원은 분야 공통 소원 셋이다.
 * - HTTP 구현과 같은 봉투를 만들어 같은 읽기([EngineReport.parse], [EngineToday.parse])를 거친다.
 */
class StubSajuEngineClient(
    private val serviceStandard: Boolean = false,
) : SajuEngineClient {

    override fun today(request: EngineTodayRequest): EngineToday {
        val random = random("today", request.date.toString(), request.birth, request.concernField)
        val results = EngineJson.mapper.createObjectNode()
        basis(results, request.birth)
        val pillar = Math.floorMod(request.date.toEpochDay() + EPOCH_DAY_SEXAGENARY_INDEX, SEXAGENARY_SIZE).toInt()
        val stem = STEMS[pillar % STEMS.size]
        val branch = BRANCHES[pillar % BRANCHES.size]
        results.putObject("iljin").apply {
            put("date", request.date.toString())
            character(putObject("cheongan"), "ganji:cheongan/${stem.first}", stem.second, random)
            character(putObject("jiji"), "ganji:jiji/${branch.first}", branch.second, random)
        }
        val energy = OHAENG.random(random)
        results.putObject("day_energy").put("kind", "fill").put("source", "cheongan").set("ohaeng", ohaeng(energy))
        timeScores(results.putObject("time_scores"), random)
        results.putObject("luck").put("direction", DIRECTIONS.getValue(energy)).set("ohaeng", ohaeng(energy))
        val item = ITEMS.random(random)
        results.putObject("good_to_carry").put("item", item).set("ohaeng", ohaeng(energy))
        results.putObject("mission_key").apply {
            putObject("energy").put("derived_from", "fill").put("kind", "fill").set("ohaeng", ohaeng(energy))
            putObject("day_tendency").put("id", if (random.nextBoolean()) "active" else "calm").put("tiebreaker", "stub")
            putArray("recommended_times")
        }
        results.putArray("materials").apply {
            listOf("iljin.cheongan", "iljin.jiji", "day-energy").forEach { id ->
                addObject().put("id", id).put("effect", "favorable").put("plain_meaning", "[stub] $id").putNull("sentence")
                    .putArray("reasons").add("[stub] $id.reason")
            }
        }
        val sentences = results.putArray("sentences")
        listOf("headline", "luck.color", "luck.direction", "good_to_carry.color", "good_to_carry.item", "mission.label", "mission.recommended_time")
            .forEach { sentence(sentences, it, "$it.stub") }
        results.putArray("notices").apply {
            if (request.birth.time == null) {
                addObject().put("id", "three-pillars-basis").apply {
                    putArray("fields").add("iljin").add("time_scores").add("mission_key")
                    putArray("sentences").add("notice.three_pillars_basis")
                    putArray("screen_text_keys")
                }
            }
        }
        if (request.birth.time == null) sentence(sentences, "notice.three_pillars_basis", "notice.three_pillars_basis")
        results.putArray("on_hold")
        return EngineToday.parse(envelope(results, TODAY_VERSION, request.requestId))
    }

    override fun report(request: EngineReportRequest): EngineReport {
        val random = random("report", request.year.toString(), request.birth, request.concernField)
        val concern = request.concernField
        val timeKnown = request.birth.time != null
        val results = EngineJson.mapper.createObjectNode()
        basis(results, request.birth)
        val thisBars = List(12) { random.nextInt(101) }
        val lastBars = List(12) { random.nextInt(101) }
        val fill = OHAENG.random(random)
        val gemSipsin = SIPSIN.random(random)

        results.putObject("hero").apply {
            putObject("flow").put("score", 50 + random.nextInt(51))
            months(putObject("good_month"), listOf(argMax(thisBars)))
            putObject("gemstone").apply {
                put("derived_from", "gyeoksin")
                set("sipsin", term("saju:sipsin/$gemSipsin"))
                set("ilgan", term("ganji:cheongan/${STEMS.random(random).first}"))
                set("ohaeng", ohaeng(OHAENG.random(random)))
            }
            putObject("energy_to_fill").put("count", 0).put("tiebreaker", "no-tie").set("ohaeng", ohaeng(fill))
        }
        results.putObject("cornerstone").put("derived_from", "fill").put("subtitle", "absent").set("ohaeng", ohaeng(fill))
        year(results.putObject("last_year"), request.year - 1, lastBars, random, last = true)
        year(results.putObject("this_year"), request.year, thisBars, random, last = false)

        val dispositions = SIPSIN.shuffled(random).take(3)
        results.putObject("innate_self").apply {
            putArray("dispositions").apply {
                dispositions.forEachIndexed { i, sipsin ->
                    addObject().put("source_slot", "stub").put("line", if (i < 2) "strength" else "weakness")
                        .set("sipsin", term("saju:sipsin/$sipsin"))
                }
            }
        }

        val kinds = if (concern == HEALTH) HEALTH_KINDS else KINDS
        val quarterKinds = List(4) { kinds.random(random) }
        results.putObject("concern_category").apply {
            put("id", concern)
            putArray("periods").apply {
                quarterKinds.forEachIndexed { i, kind ->
                    val months = (i * 3 + 1..i * 3 + 3).toList()
                    addObject().apply {
                        put("quarter", i + 1)
                        putArray("months").apply { months.forEach(::add) }
                        set("label", term("saju:report-period-kind/$kind", "[stub] $kind"))
                        put("highlighted", i == 0)
                        put("average", (thisBars.subList(i * 3, i * 3 + 3).average() * 10).roundToInt() / 10.0)
                    }
                }
            }
            if (serviceStandard) {
                keyed(putArray("good_for"), "concern.$concern.good_for")
                keyed(putArray("careful_with"), "concern.$concern.careful_with")
            }
        }

        val counts = distribution(fill, if (timeKnown) 8 else 6, random)
        results.putObject("lacking_energy").apply {
            put("character_count", counts.values.sum())
            putArray("distribution").apply {
                OHAENG.forEach { addObject().put("count", counts.getValue(it)).set("ohaeng", ohaeng(it)) }
            }
        }

        val sentences = results.putArray("sentences")
        reportSentences(sentences, concern, dispositions, quarterKinds)
        val orders = listOf("first", "second", "third")
        orders.forEachIndexed { i, order ->
            // 소원 글은 소원 길이 제한(18자) 안이어야 그대로 소원으로 정할 수 있다
            sentences.addObject().put("field", "wish.concern_wide").put("key", "wish.concern_wide.$concern.$order")
                .put("text", "[stub] 공통 소원 ${i + 1}")
                .putObject("selected_by").put("concern-category", concern).put("display-order", order)
        }
        results.putArray("recommended_wishes").apply {
            orders.forEachIndexed { i, order ->
                addObject().put("display_order", i + 1).put("field", "wish.concern_wide")
                    .put("key", "wish.concern_wide.$concern.$order").put("source", "concern-wide")
            }
        }
        results.putObject("evidence")
        results.putArray("notices").apply {
            if (!timeKnown) {
                addObject().put("id", "three-pillars-basis").apply {
                    putArray("fields").add("hero").add("lacking_energy.distribution")
                    putArray("sentences").add("notice.may_change").add("notice.six_characters.bars")
                    putArray("screen_text_keys")
                }
            }
        }
        if (!timeKnown) {
            sentence(sentences, "notice.may_change", "notice.may_change")
            sentence(sentences, "notice.six_characters.bars", "notice.six_characters.bars")
        }
        results.putArray("jeolip_questions")
        results.putArray("on_hold")
        return EngineReport.parse(envelope(results, REPORT_VERSION, request.requestId))
    }

    private fun reportSentences(sentences: ArrayNode, concern: String, dispositions: List<String>, quarterKinds: List<String>) {
        listOf(
            "hero.headline", "hero.gemstone.modifier.sipsin", "hero.gemstone.stone",
            "last_year.introduction", "last_year.text", "last_year.low_month.headline",
            "last_year.incoming_energy.headline", "last_year.incoming_energy.name", "last_year.incoming_energy.description",
            "innate_self.others_view",
            "this_year.throughline", "this_year.headline", "this_year.incoming_energy.name",
            "this_year.incoming_energy.description", "this_year.incoming_energy.interaction", "this_year.changes.timing",
            "lacking_energy.text", "lacking_energy.practice",
            "lacking_energy.how_to_fill.color", "lacking_energy.how_to_fill.time", "lacking_energy.how_to_fill.concern_action",
            "cornerstone.name", "cornerstone.subtitle",
        ).forEach { sentence(sentences, it, "$it.stub") }
        // 호칭 자리표는 제품 서버가 채우므로 stub도 남겨 둔다
        sentences.addObject().put("field", "innate_self.introduction").put("key", "innate_self.introduction.stub")
            .put("text", "[stub] {form_of_address} innate_self.introduction").putObject("selected_by")
        sentences.addObject().put("field", "innate_self.others_view_note").put("key", "innate_self.others_view_note.stub")
            .put("text", "[stub] {form_of_address} innate_self.others_view_note").putObject("selected_by")
        sentences.addObject().put("field", "this_year.changes.flow").put("key", "this_year.changes.flow.stub")
            .put("text", "[stub] last → [stub] this").putObject("selected_by")
        ORDINALS.take(2).forEach { ordinal ->
            sentence(sentences, "innate_self.core_energy.description", "innate_self.core_energy.description.$ordinal", "ordinal" to ordinal)
            sentence(
                sentences, "innate_self.closing", "innate_self.closing.$ordinal.$concern",
                "ordinal" to ordinal, "concern-category" to concern,
            )
        }
        ORDINALS.forEach { ordinal ->
            sentence(sentences, "innate_self.core_energy.metaphor", "innate_self.core_energy.metaphor.$ordinal", "ordinal" to ordinal)
        }
        // 들어오는 기운 이야기(도착, 만남, 그래서). 합 문장은 내지 않는다
        listOf("arrival", "meeting", "outcome").forEach { part ->
            sentence(sentences, "this_year.incoming_energy.$part", "this_year.incoming_energy.$part.$concern", "concern-category" to concern)
        }
        ORDINALS.forEach { ordinal ->
            sentence(sentences, "innate_self.chip.strong", "innate_self.chip.strong.$ordinal", "ordinal" to ordinal)
            sentence(sentences, "innate_self.chip.weak", "innate_self.chip.weak.$ordinal", "ordinal" to ordinal)
            sentence(sentences, "lacking_energy.prone_to", "lacking_energy.prone_to.$ordinal", "ordinal" to ordinal)
        }
        dispositions.forEachIndexed { i, sipsin ->
            val line = if (i < 2) "strength" else "weakness"
            sentence(sentences, "innate_self.dispositions.$line", "innate_self.dispositions.$line.$sipsin", "sipsin" to sipsin)
        }
        listOf("halves" to "sang", "halves" to "ha").forEach { (name, half) ->
            sentence(sentences, "this_year.halves.text", "this_year.halves.text.$half", name to half)
        }
        listOf("people", "mind").forEach { aspect ->
            listOf("last-year", "this-year").forEach { tense ->
                sentence(sentences, "this_year.changes.$aspect", "this_year.changes.$aspect.$tense", "tense" to tense)
            }
        }
        if (concern == HEALTH) {
            listOf(
                "concern.health.introduction.body_tendency", "concern.health.text.fact", "concern.health.periods.common",
                "concern.health.periods.rhythm", "concern.health.periods.body_tendency",
                "concern.health.good_for.body_tendency", "concern.health.good_for.rest", "concern.health.good_for.incoming",
                "concern.health.careful_with.body_tendency", "concern.health.careful_with.rest", "concern.health.careful_with.fatigue",
            ).forEach { sentence(sentences, it, "$it.stub") }
            listOf("general", "highlighted").forEach { highlighted ->
                sentence(sentences, "concern.health.periods.opening", "concern.health.periods.opening.$highlighted", "highlighted" to highlighted)
                sentence(sentences, "concern.health.periods.breathing_space", "concern.health.periods.breathing_space.$highlighted", "highlighted" to highlighted)
            }
        } else {
            listOf("introduction", "metaphor").forEach { sentence(sentences, "concern.$concern.$it", "concern.$concern.$it.stub") }
            quarterKinds.toSet().forEach { kind ->
                listOf("general", "highlighted").forEach { highlighted ->
                    sentence(
                        sentences, "concern.$concern.periods.headline", "concern.$concern.periods.headline.$kind.$highlighted",
                        "periods" to kind, "highlighted" to highlighted,
                    )
                }
            }
            ORDINALS.forEach { sentence(sentences, "concern.$concern.good_for", "concern.$concern.good_for.$it", "ordinal" to it) }
            ORDINALS.take(2).forEach {
                sentence(sentences, "concern.$concern.careful_with.weakness", "concern.$concern.careful_with.weakness.$it", "ordinal" to it)
            }
            sentence(sentences, "concern.$concern.careful_with.low_month", "concern.$concern.careful_with.low_month")
        }
    }

    private fun year(node: ObjectNode, year: Int, bars: List<Int>, random: Random, last: Boolean) {
        node.put("year", year)
        node.putArray("month_bars").apply {
            bars.forEachIndexed { i, height -> addObject().put("month", i + 1).put("bar_height", height).put("magnitude_determined", true) }
        }
        months(node.putObject("low_month"), listOf(argMin(bars)))
        if (last) {
            months(node.putObject("heavy_period"), listOf(argMin(bars)))
            months(node.putObject("respite_period"), listOf(argMax(bars)))
        } else {
            node.putArray("halves").apply {
                listOf("sang" to bars.subList(0, 6), "ha" to bars.subList(6, 12)).forEach { (half, values) ->
                    addObject().put("half", half).put("average", (values.average() * 10).roundToInt() / 10.0)
                        .set("kind", term("saju:report-half-kind/stub", "[stub] $half"))
                }
            }
        }
        node.putObject("seun").putObject("cheongan").set("ohaeng", ohaeng(OHAENG.random(random)))
    }

    private fun timeScores(node: ObjectNode, random: Random) {
        val scores = List(12) { 50 + random.nextInt(51) }
        node.put("day_base_score", 50 + random.nextInt(51))
        node.putArray("sijin").apply {
            BRANCHES.forEachIndexed { i, branch ->
                addObject().apply {
                    set("jiji", term("ganji:jiji/${branch.first}", branch.first))
                    put("start", SIJIN_START[i])
                    put("end", SIJIN_START[(i + 1) % 12])
                    set("ohaeng", ohaeng(branch.second))
                    put("score", scores[i])
                }
            }
        }
        node.putArray("day_parts").apply {
            DAY_PARTS.forEach { (id, indexes) ->
                addObject().apply {
                    put("id", id)
                    putArray("sijin").apply { indexes.forEach { add(term("ganji:jiji/${BRANCHES[it].first}", BRANCHES[it].first)) } }
                    put("start", SIJIN_START[indexes.first()])
                    put("end", SIJIN_START[(indexes.last() + 1) % 12])
                    put("score", indexes.map { scores[it] }.average().roundToInt())
                }
            }
        }
    }

    private fun basis(results: ObjectNode, birth: EngineBirth) {
        results.putObject("basis")
            .put("profile", EngineRequestWriter.PROFILE)
            .put("structure_hash", STUB)
            .put("asset_hash", STUB)
            .put("wonguk_format", if (birth.time != null) "four-pillars" else "three-pillars")
    }

    private fun character(node: ObjectNode, id: String, element: String, random: Random) {
        node.set("character", term(id, id.substringAfterLast('/')))
        node.set("ohaeng", ohaeng(element))
        node.set("sipsin", term("saju:sipsin/${SIPSIN.random(random)}"))
        node.put("effect", if (random.nextBoolean()) "favorable" else "less-favorable")
    }

    private fun keyed(array: ArrayNode, prefix: String) {
        ORDINALS.forEachIndexed { i, ordinal ->
            array.addObject().put("display_order", i + 1).put("field", prefix).put("key", "$prefix.$ordinal").put("source", "saju")
        }
    }

    private fun months(node: ObjectNode, months: List<Int>) {
        node.putArray("months").apply { months.forEach(::add) }
        node.putObject("representative_month").put("month", months.first()).put("tiebreaker", "no-tie")
    }

    private fun sentence(sentences: ArrayNode, field: String, key: String, vararg selectedBy: Pair<String, String>) {
        sentences.addObject().apply {
            put("field", field)
            put("key", key)
            putObject("selected_by").apply { selectedBy.forEach { (name, value) -> put(name, value) } }
            put("text", "[stub] $key")
        }
    }

    private fun distribution(absent: String, total: Int, random: Random): Map<String, Int> {
        val counts = OHAENG.associateWith { 0 }.toMutableMap()
        val others = OHAENG - absent
        repeat(total) { counts.merge(others.random(random), 1, Int::plus) }
        return counts
    }

    private fun envelope(results: ObjectNode, question: String, requestId: String): String {
        val root = EngineJson.mapper.createObjectNode()
        root.set("results", results)
        root.putArray("per_subject")
        root.putArray("warnings")
        root.putObject("metadata")
            .put("api", "v1")
            .put("engine", STUB)
            .put("knowledge_base_version", STUB)
            .put("channel", STUB)
            .put("question", question)
            .put("profile", EngineRequestWriter.PROFILE)
            .put("request_id", requestId)
        return EngineJson.mapper.writeValueAsString(root)
    }

    private fun term(id: String, label: String = id.substringAfterLast('/')): ObjectNode =
        EngineJson.mapper.createObjectNode().put("id", id).put("label", label)

    private fun ohaeng(name: String): ObjectNode = term("ganji:ohaeng/$name", name)

    private fun argMax(values: List<Int>): Int = values.indexOf(values.max()) + 1

    private fun argMin(values: List<Int>): Int = values.indexOf(values.min()) + 1

    private fun random(question: String, scope: String, birth: EngineBirth, concern: String): Random {
        val seed = listOf(question, scope, birth.date, birth.time, birth.calendar, birth.leapMonth, birth.sex, concern).joinToString("|")
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray())
        return Random(digest.take(8).fold(0L) { acc, byte -> (acc shl 8) or (byte.toLong() and 0xff) })
    }

    private fun <T> List<T>.random(random: Random): T = this[random.nextInt(size)]

    private fun <T> List<T>.shuffled(random: Random): List<T> = toMutableList().also { it.shuffle(random) }

    private companion object {
        const val STUB = "stub"
        const val HEALTH = "health"
        const val REPORT_VERSION = "saju.report@2.4.0"
        const val TODAY_VERSION = "saju.today@1.2.0"

        /** 1970-01-01이 신사(60갑자의 열여덟째)다 */
        const val EPOCH_DAY_SEXAGENARY_INDEX = 17L
        const val SEXAGENARY_SIZE = 60L

        val OHAENG = listOf("mok", "hwa", "to", "geum", "su")
        val STEMS = listOf(
            "gap" to "mok", "eul" to "mok", "byeong" to "hwa", "jeong" to "hwa", "mu" to "to",
            "gi" to "to", "gyeong" to "geum", "sin" to "geum", "im" to "su", "gye" to "su",
        )
        val BRANCHES = listOf(
            "ja" to "su", "chuk" to "to", "in" to "mok", "myo" to "mok", "jin" to "to", "sa" to "hwa",
            "o" to "hwa", "mi" to "to", "sin" to "geum", "yu" to "geum", "sul" to "to", "hae" to "su",
        )
        val SIJIN_START = listOf("23:30", "01:30", "03:30", "05:30", "07:30", "09:30", "11:30", "13:30", "15:30", "17:30", "19:30", "21:30")
        val DAY_PARTS = listOf(
            "dawn" to listOf(1, 2), "morning" to listOf(3, 4), "daytime" to listOf(5, 6, 7),
            "evening" to listOf(8, 9, 10), "night" to listOf(11, 0),
        )
        val DIRECTIONS = mapOf("mok" to "east", "hwa" to "south", "to" to "center", "geum" to "west", "su" to "north")
        val ITEMS = listOf("notebook", "watch", "handkerchief", "pen")
        val SIPSIN = listOf("bigyeon", "geopjae", "siksin", "sanggwan", "pyeonjae", "jeongjae", "pyeongwan", "jeonggwan", "pyeonin", "jeongin")
        val KINDS = listOf("opening", "breathing-space", "light", "cautious")
        val HEALTH_KINDS = listOf("opening", "breathing-space", "consolidating", "adapting")
        val ORDINALS = listOf("one", "two", "three")
    }
}
