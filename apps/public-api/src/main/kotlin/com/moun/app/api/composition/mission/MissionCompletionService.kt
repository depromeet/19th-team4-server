package com.moun.app.api.composition.mission

import com.moun.app.api.mission.service.DailyMissionService
import org.springframework.beans.factory.ObjectProvider
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.time.Clock
import java.time.LocalDate

@Service
class MissionCompletionService(
    private val missions: DailyMissionService,
    private val stones: ObjectProvider<MissionStoneReader>,
    private val clock: Clock,
    private val transactions: TransactionTemplate,
) {
    fun complete(memberId: Long, id: Long, record: String?): MissionStoneResponse {
        val requestedAt = clock.instant()
        return checkNotNull(transactions.execute {
            val dailyMissionId = missions.complete(memberId, id, record, requestedAt)
            stones.getObject().getByDailyMissionId(dailyMissionId, memberId)
        })
    }
}

fun interface MissionStoneReader {
    fun getByDailyMissionId(dailyMissionId: Long, memberId: Long): MissionStoneResponse
}

data class MissionStoneResponse(
    val id: Long,
    val wishId: Long,
    val type: String,
    val element: String,
    val status: String,
    val stackOrder: Int?,
    val stoneDate: LocalDate,
    val dailyMissionId: Long?,
)
