package com.moun.app.api.mission.service

import com.moun.app.domain.mission.error.MissionErrorCode
import com.moun.app.domain.mission.repository.DailyMissionRepository
import com.moun.app.domain.mission.repository.MissionRecordRepository
import com.moun.app.domain.mission.repository.MissionRepository
import com.moun.app.support.error.DomainException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class DailyMissionQueryService(
    private val dailyMissions: DailyMissionRepository,
    private val missions: MissionRepository,
    private val records: MissionRecordRepository,
) {
    @Transactional(readOnly = true)
    fun getRecord(dailyMissionId: Long, memberId: Long): MissionRecordView {
        val daily = dailyMissions.findByIdAndMemberId(dailyMissionId, memberId)
            ?: throw DomainException(MissionErrorCode.MISSION_NOT_FOUND)
        val title = daily.snapshot?.title ?: missions.findById(daily.missionId).orElseThrow().title
        return MissionRecordView(title, records.findByDailyMissionId(daily.id)?.content)
    }
}

data class MissionRecordView(val name: String, val record: String?)
