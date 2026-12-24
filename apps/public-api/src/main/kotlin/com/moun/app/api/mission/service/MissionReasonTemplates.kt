package com.moun.app.api.mission.service

import com.moun.app.domain.mission.entity.Mission
import tools.jackson.databind.json.JsonMapper

internal object MissionReasonTemplates {
    private val document = requireNotNull(javaClass.getResourceAsStream("/missions/saju-reason-templates.yml")).use {
        JsonMapper.builder().build().readTree(it)
    }

    private fun base(mission: Mission) = mission.means?.let { document["templates"][mission.element.name]?.get(it) }

    fun supports(mission: Mission): Boolean = base(mission) != null

    fun render(mission: Mission, time: String, tone: String?): String {
        val reason = requireNotNull(base(mission)).asString().replace("{time}", time)
        val suffix = tone?.let { document["toneLines"][it]?.asString() }
        return listOfNotNull(reason, suffix).joinToString(" ")
    }
}
