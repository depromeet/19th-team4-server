package com.moun.app.client.sajuontology.json

import com.moun.app.client.sajuontology.EngineReport
import com.moun.app.client.sajuontology.EngineTerm
import tools.jackson.databind.JsonNode

/** 결과 리포트 원문을 값 타입으로 읽는다. HTTP 응답, stub, 저장한 원문이 모두 이 길을 지난다 */
internal object EngineReportReader {

    fun read(raw: String): EngineReport {
        val envelope = EngineJson.envelope(raw)
        val results = envelope.results
        return EngineReport(
            raw = raw,
            version = envelope.version,
            hero = results.child("hero")?.let(::hero),
            cornerstone = results.child("cornerstone").ohaeng("ohaeng"),
            lastYear = results.child("last_year")?.let(::year),
            thisYear = results.child("this_year")?.let(::year),
            innateSelf = results.child("innate_self")?.let { self ->
                EngineReport.InnateSelf(
                    self.array("dispositions").map { EngineReport.Disposition(it.term("sipsin")?.localName, it.string("line")) },
                )
            },
            concern = results.child("concern_category")?.let(::concern),
            lackingEnergy = results.child("lacking_energy")?.let { lacking ->
                EngineReport.LackingEnergy(
                    lacking.array("distribution").map { EngineReport.OhaengCount(it.ohaeng("ohaeng"), it.integer("count")) },
                )
            },
            sentences = results.sentences(),
            recommendedWishes = results.array("recommended_wishes").mapNotNull { wish ->
                val order = wish.integer("display_order") ?: return@mapNotNull null
                val key = wish.string("key") ?: return@mapNotNull null
                EngineReport.RecommendedWish(order, wish.string("field"), key, wish.string("source"))
            },
            notices = results.notices(),
            onHold = results.onHold(),
        )
    }

    private fun hero(hero: JsonNode) = EngineReport.Hero(
        flowScore = hero.child("flow").integer("score"),
        goodMonth = months(hero.child("good_month")),
        gemstone = hero.child("gemstone")?.let { gem ->
            EngineReport.Gemstone(
                derivedFrom = gem.string("derived_from"),
                sipsin = gem.term("sipsin")?.localName,
                ilgan = gem.term("ilgan")?.localName,
                ohaeng = gem.ohaeng("ohaeng"),
            )
        },
        energyToFill = hero.child("energy_to_fill").ohaeng("ohaeng"),
        concernTiming = hero.child("concern_timing")?.let { timing ->
            EngineReport.ConcernTiming(
                kind = timing.string("kind"),
                label = timing.string("label"),
                months = EngineReport.Months(timing.integers("months"), timing.child("representative_month").integer("month")),
            )
        },
    )

    private fun year(year: JsonNode) = EngineReport.ReportYear(
        year = year.integer("year"),
        monthBars = year.array("month_bars").mapNotNull { bar ->
            val month = bar.integer("month") ?: return@mapNotNull null
            EngineReport.MonthBar(month, bar.integer("bar_height"))
        },
        lowMonth = months(year.child("low_month")),
        heavyPeriod = months(year.child("heavy_period")),
        respitePeriod = months(year.child("respite_period")),
        halves = year.array("halves").mapNotNull { half ->
            val name = half.string("half") ?: return@mapNotNull null
            EngineReport.Half(name, half.decimal("average"), half.term("kind"))
        },
        seunStemOhaeng = year.child("seun").child("cheongan").ohaeng("ohaeng"),
    )

    private fun concern(concern: JsonNode): EngineReport.Concern? {
        val id = concern.string("id") ?: return null
        return EngineReport.Concern(
            id = id,
            periods = concern.arrayWithNulls("periods").map { period -> period?.let(::period) },
            goodFor = keyed(concern, "good_for"),
            carefulWith = keyed(concern, "careful_with"),
        )
    }

    private fun period(period: JsonNode): EngineReport.Period? {
        val quarter = period.integer("quarter") ?: return null
        val label: EngineTerm? = period.term("label")
        return EngineReport.Period(quarter, period.integers("months"), label, period.bool("highlighted") ?: false, period.decimal("average"))
    }

    private fun keyed(concern: JsonNode, name: String): List<EngineReport.KeyedSentence>? =
        concern.child(name)?.takeIf { it.isArray }?.let {
            concern.array(name).mapNotNull { item ->
                val order = item.integer("display_order") ?: return@mapNotNull null
                val key = item.string("key") ?: return@mapNotNull null
                EngineReport.KeyedSentence(order, key)
            }
        }

    private fun months(node: JsonNode?): EngineReport.Months? = node?.let {
        EngineReport.Months(it.integers("months"), it.child("representative_month").integer("month"))
    }
}
