package com.moun.app.api.saju.engine

import com.moun.app.api.saju.engine.dto.VocabularyTerm
import com.moun.app.client.sajuontology.EngineOhaeng
import com.moun.app.client.sajuontology.EngineTerm
import com.moun.app.domain.saju.calculation.ganji.EarthlyBranch
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import com.moun.app.domain.saju.calculation.ganji.HeavenlyStem
import com.moun.app.domain.saju.calculation.ganji.Pillar

/**
 * 서버 로직이 쓰는 엔진 어휘를 서버 enum으로 바꾼다. 그 밖의 어휘는 `{id, label}` 그대로 둔다.
 *
 * 로컬 이름이 겹치는 값이 있어(천간 `sin` 辛, 지지 `sin` 申) 늘 전체 ID로 찾는다.
 * 표시용 label이 아니라 ID로 읽어 화면 문구가 바뀌어도 흔들리지 않는다. 모르는 ID면 null이다.
 */
object EngineVocabulary {

    private val ELEMENTS: Map<EngineOhaeng, FiveElement> = mapOf(
        EngineOhaeng.MOK to FiveElement.WOOD,
        EngineOhaeng.HWA to FiveElement.FIRE,
        EngineOhaeng.TO to FiveElement.EARTH,
        EngineOhaeng.GEUM to FiveElement.METAL,
        EngineOhaeng.SU to FiveElement.WATER,
    )

    private val STEMS: Map<String, HeavenlyStem> = listOf(
        "gap", "eul", "byeong", "jeong", "mu", "gi", "gyeong", "sin", "im", "gye",
    ).mapIndexed { i, name -> "ganji:cheongan/$name" to HeavenlyStem.of(i) }.toMap()

    private val BRANCHES: Map<String, EarthlyBranch> = listOf(
        "ja", "chuk", "in", "myo", "jin", "sa", "o", "mi", "sin", "yu", "sul", "hae",
    ).mapIndexed { i, name -> "ganji:jiji/$name" to EarthlyBranch.of(i) }.toMap()

    fun element(ohaeng: EngineOhaeng?): FiveElement? = ohaeng?.let(ELEMENTS::get)

    fun pillar(stem: EngineTerm?, branch: EngineTerm?): Pillar? {
        val s = stem?.let { STEMS[it.id] } ?: return null
        val b = branch?.let { BRANCHES[it.id] } ?: return null
        return Pillar(s, b)
    }

    fun term(term: EngineTerm): VocabularyTerm = VocabularyTerm(term.id, term.label)
}
