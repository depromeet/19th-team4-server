package com.moun.app.domain.mission.entity

import com.moun.app.domain.saju.calculation.ganji.FiveElement
import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated

@Embeddable
data class MissionSnapshot(
    @Column(name = "snapshot_code", length = 64)
    val code: String?,
    @Column(name = "snapshot_element", length = 16)
    @Enumerated(EnumType.STRING)
    val element: FiveElement,
    @Column(name = "snapshot_title")
    val title: String,
    @Column(name = "snapshot_description", columnDefinition = "text")
    val description: String,
    @Column(name = "snapshot_means", length = 16)
    val means: String?,
    @Column(name = "snapshot_writer_hint")
    val writerHint: String?,
    @Column(name = "snapshot_duration_minutes")
    val durationMinutes: Int?,
    @Column(name = "snapshot_recommended_time", length = 32)
    val recommendedTime: String?,
    @Column(name = "snapshot_illustration_url", length = 512)
    val illustrationUrl: String?,
) {
    companion object {
        fun from(mission: Mission) = MissionSnapshot(
            mission.code, mission.element, mission.title, mission.description, mission.means,
            mission.writerHint, mission.durationMinutes, mission.recommendedTime, mission.illustrationUrl,
        )
    }
}
