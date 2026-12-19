package com.moun.app.api.mission.service

import com.moun.app.domain.mission.entity.Mission
import com.moun.app.domain.saju.calculation.ganji.FiveElement

internal object MissionReasonTemplates {
    private val colors = mapOf(
        FiveElement.WOOD to "초록색과 청록색", FiveElement.FIRE to "빨간색과 주황색",
        FiveElement.EARTH to "노란색과 황토색", FiveElement.METAL to "흰색과 은색",
        FiveElement.WATER to "검은색과 남색",
    )

    fun supports(mission: Mission): Boolean = when (mission.means) {
        "COLOR" -> true
        "TIME" -> mission.element != FiveElement.WATER
        "REST" -> mission.element == FiveElement.WATER
        else -> false
    }

    fun render(mission: Mission, time: String, tone: String?): String {
        val base = when (mission.means) {
            "COLOR" -> "${colors.getValue(mission.element)}은 ${mission.element.korean} 기운의 색이에요."
            "TIME" -> "${time}은 ${mission.element.korean} 기운의 시간이에요."
            "REST" -> "물의 기운은 밤에 쉬어 가는 시간과 연결돼요."
            else -> error("지원하지 않는 미션 수단: ${mission.means}")
        }
        return when (tone) {
            "ACTIVE" -> "$base 몸을 움직이기 좋은 날이에요."
            "CALM" -> "$base 조용히 보내기 좋은 날이에요."
            else -> base
        }
    }
}
