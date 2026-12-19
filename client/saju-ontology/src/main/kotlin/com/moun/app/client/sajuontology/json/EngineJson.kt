package com.moun.app.client.sajuontology.json

import com.moun.app.client.sajuontology.EngineNotice
import com.moun.app.client.sajuontology.EngineOhaeng
import com.moun.app.client.sajuontology.EngineOnHold
import com.moun.app.client.sajuontology.EngineSentence
import com.moun.app.client.sajuontology.EngineSentences
import com.moun.app.client.sajuontology.EngineTerm
import com.moun.app.client.sajuontology.EngineVersion
import tools.jackson.core.JacksonException
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

/*
 * 엔진 응답은 계약이 넓어질 수 있어 타입으로 통째로 읽지 않고 JSON 트리에서 쓰는 칸만 꺼낸다.
 * 모르는 칸, 경고 코드, 어휘 값은 무시하고, 칸이 없거나 null이면 null이다(기본값으로 채우지 않는다).
 */

internal object EngineJson {
    val mapper: JsonMapper = JsonMapper.builder().build()

    /** 봉투를 읽어 `results`와 판 정보를 꺼낸다 */
    fun envelope(raw: String): Envelope {
        val root = try {
            mapper.readTree(raw)
        } catch (e: JacksonException) {
            throw IllegalArgumentException("엔진 응답이 JSON이 아닙니다", e)
        }
        val results = requireNotNull(root.child("results")?.takeIf { it.isObject }) { "엔진 응답에 results가 없습니다" }
        val metadata = root.child("metadata")
        val question = requireNotNull(metadata.string("question")) { "엔진 응답에 metadata.question이 없습니다" }
        val basis = results.child("basis")
        val version = EngineVersion(
            question = question,
            knowledgeBaseVersion = metadata.string("knowledge_base_version"),
            channel = metadata.string("channel"),
            profile = basis.string("profile") ?: metadata.string("profile"),
            structureHash = basis.string("structure_hash"),
            assetHash = basis.string("asset_hash"),
            wongukFormat = basis.string("wonguk_format"),
        )
        return Envelope(results, version)
    }

    class Envelope(val results: JsonNode, val version: EngineVersion)
}

internal fun JsonNode?.child(name: String): JsonNode? = this?.get(name)?.takeUnless { it.isNull || it.isMissingNode }

internal fun JsonNode?.string(name: String): String? = child(name)?.takeIf { it.isString }?.stringValue()

internal fun JsonNode?.integer(name: String): Int? = child(name)?.takeIf { it.isNumber }?.intValue()

internal fun JsonNode?.decimal(name: String): Double? = child(name)?.takeIf { it.isNumber }?.doubleValue()

internal fun JsonNode?.bool(name: String): Boolean? = child(name)?.takeIf { it.isBoolean }?.booleanValue()

internal fun JsonNode?.array(name: String): List<JsonNode> =
    child(name)?.takeIf { it.isArray }?.values()?.filterNot { it.isNull } ?: emptyList()

/** 배열 칸을 읽되 null 자리도 남긴다. 분기처럼 자리 차례가 뜻을 가질 때 쓴다 */
internal fun JsonNode?.arrayWithNulls(name: String): List<JsonNode?> =
    child(name)?.takeIf { it.isArray }?.values()?.map { node -> node.takeUnless { it.isNull } } ?: emptyList()

internal fun JsonNode?.integers(name: String): List<Int> = array(name).filter { it.isNumber }.map { it.intValue() }

internal fun JsonNode?.strings(name: String): List<String> = array(name).filter { it.isString }.map { it.stringValue() }

internal fun JsonNode.asTerm(): EngineTerm? {
    val id = string("id") ?: return null
    return EngineTerm(id, string("label") ?: id)
}

internal fun JsonNode?.term(name: String): EngineTerm? = child(name)?.asTerm()

internal fun JsonNode?.ohaeng(name: String): EngineOhaeng? = EngineOhaeng.ofId(child(name).string("id"))

internal fun JsonNode.sentences(): EngineSentences = EngineSentences(
    array("sentences").mapNotNull { node ->
        val field = node.string("field") ?: return@mapNotNull null
        val key = node.string("key") ?: return@mapNotNull null
        val selectedBy = node.child("selected_by")?.takeIf { it.isObject }?.properties()
            ?.filter { it.value.isValueNode && !it.value.isNull }
            ?.associate { it.key to it.value.asString() }
            .orEmpty()
        EngineSentence(field, key, selectedBy, node.string("text"))
    },
)

internal fun JsonNode.notices(): List<EngineNotice> = array("notices").mapNotNull { node ->
    val id = node.string("id") ?: return@mapNotNull null
    EngineNotice(id, node.strings("fields"), node.strings("sentences"), node.strings("screen_text_keys"))
}

internal fun JsonNode.onHold(): List<EngineOnHold> = array("on_hold").mapNotNull { node ->
    val field = node.string("field") ?: return@mapNotNull null
    EngineOnHold(field, node.strings("reasons"), node.bool("partial") ?: false)
}
