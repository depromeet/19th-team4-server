package com.moun.app.api.composition.mission

import com.moun.app.api.mission.service.DailyMissionService
import com.moun.app.api.stone.dto.StoneResponse
import com.moun.app.api.stone.service.StoneMissionService
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.time.Clock

@Service
class MissionCompletionService(
    private val missions: DailyMissionService,
    private val stones: StoneMissionService,
    private val clock: Clock,
    private val transactions: TransactionTemplate,
) {
    fun complete(memberId: Long, id: Long, record: String?): StoneResponse {
        val requestedAt = clock.instant()
        return checkNotNull(transactions.execute {
            val dailyMissionId = missions.complete(memberId, id, record, requestedAt)
            stones.getByDailyMissionId(dailyMissionId, memberId)
        })
    }
}
