package com.moun.app.client.sajuontology.json

import com.moun.app.client.sajuontology.EngineToday
import tools.jackson.databind.JsonNode
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** 오늘 원문을 값 타입으로 읽는다. HTTP 응답, stub, 저장한 원문이 모두 이 길을 지난다 */
internal object EngineTodayReader {

    fun read(raw: String): EngineToday {
        val envelope = EngineJson.envelope(raw)
        val results = envelope.results
        return EngineToday(
            raw = raw,
            version = envelope.version,
            iljin = results.child("iljin")?.let { iljin ->
                EngineToday.Iljin(date(iljin.string("date")), character(iljin.child("cheongan")), character(iljin.child("jiji")))
            },
            timeScores = results.child("time_scores")?.let(::timeScores),
            luck = results.child("luck")?.let { EngineToday.Luck(it.ohaeng("ohaeng"), it.string("direction")) },
            goodToCarry = results.child("good_to_carry")?.let { EngineToday.GoodToCarry(it.ohaeng("ohaeng"), it.string("item")) },
            missionKey = results.child("mission_key")?.let { key ->
                EngineToday.MissionKey(key.child("energy").ohaeng("ohaeng"), key.child("day_tendency").string("id"))
            },
            materials = results.array("materials").mapNotNull { material ->
                val id = material.string("id") ?: return@mapNotNull null
                EngineToday.Material(id, material.string("effect"), material.string("plain_meaning"), material.strings("reasons"), material.string("sentence"))
            },
            sentences = results.sentences(),
            notices = results.notices(),
            onHold = results.onHold(),
        )
    }

    private fun character(node: JsonNode?): EngineToday.IljinCharacter? {
        val character = node.term("character") ?: return null
        return EngineToday.IljinCharacter(character, node.ohaeng("ohaeng"), node.term("sipsin"), node.string("effect"))
    }

    private fun timeScores(scores: JsonNode) = EngineToday.TimeScores(
        dayBaseScore = scores.integer("day_base_score"),
        sijin = scores.array("sijin").map {
            EngineToday.Sijin(it.term("jiji"), it.string("start"), it.string("end"), it.ohaeng("ohaeng"), it.integer("score"))
        },
        dayParts = scores.array("day_parts").mapNotNull { part ->
            val id = part.string("id") ?: return@mapNotNull null
            EngineToday.DayPart(id, part.array("sijin").mapNotNull { it.asTerm() }, part.string("start"), part.string("end"), part.integer("score"))
        },
    )

    private fun date(value: String?): LocalDate? = try {
        value?.let(LocalDate::parse)
    } catch (e: DateTimeParseException) {
        null
    }
}
