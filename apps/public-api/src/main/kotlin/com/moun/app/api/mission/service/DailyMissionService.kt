package com.moun.app.api.mission.service

import com.moun.app.api.fortune.service.DailyFortuneService
import com.moun.app.api.mission.config.MissionProperties
import com.moun.app.api.mission.dto.DailyMissionResponse
import com.moun.app.api.saju.profile.service.SajuProfileReader
import com.moun.app.api.wish.service.WishService
import com.moun.app.domain.common.time.BusinessDay
import com.moun.app.domain.member.repository.MemberRepository
import com.moun.app.domain.mission.entity.DailyMission
import com.moun.app.domain.mission.entity.DailyMissionStatus
import com.moun.app.domain.mission.entity.Mission
import com.moun.app.domain.mission.entity.MissionRecord
import com.moun.app.domain.mission.error.MissionErrorCode
import com.moun.app.domain.mission.event.DailyMissionCompleted
import com.moun.app.domain.mission.repository.DailyMissionRepository
import com.moun.app.domain.mission.repository.MissionRecordRepository
import com.moun.app.domain.mission.repository.MissionRepository
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import com.moun.app.domain.wish.error.WishErrorCode
import com.moun.app.support.error.DomainException
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionTemplate
import java.time.Instant
import java.time.LocalDate

@Service
class DailyMissionService(
    private val members: MemberRepository,
    private val missions: MissionRepository,
    private val dailyMissions: DailyMissionRepository,
    private val records: MissionRecordRepository,
    private val wishes: WishService,
    private val profiles: SajuProfileReader,
    private val fortunes: DailyFortuneService,
    private val explanation: MissionExplanationGenerator,
    private val events: ApplicationEventPublisher,
    private val transactions: TransactionTemplate,
    private val properties: MissionProperties,
    private val businessDay: BusinessDay,
) {
    fun getOrAssignSummary(memberId: Long, missionDate: LocalDate): DailyMissionSummary {
        val daily = getOrAssign(memberId, missionDate)
        return DailyMissionSummary(daily.id, catalogEntry(daily).title, daily.missionDate, daily.status)
    }

    fun getToday(memberId: Long): DailyMissionResponse = detail(getOrAssign(memberId, businessDay.today()))

    fun redraw(memberId: Long, id: Long): DailyMissionResponse {
        val date = businessDay.today()
        val daily = checkNotNull(transactions.execute {
            lockMember(memberId)
            val previous = ownedForUpdate(memberId, id)
            previous.requireDate(date)
            if (previous.status == DailyMissionStatus.REPLACED) {
                return@execute checkNotNull(dailyMissions.findFirstByMemberIdAndMissionDateOrderByDrawNoDesc(memberId, date))
            }

            previous.replace()
            val next = choose(memberId, date, catalogEntry(previous).element, previous.missionId)
            dailyMissions.save(DailyMission(memberId, previous.wishId, next.id, date, previous.foundationElement, drawNo = 2))
        })
        return detail(daily)
    }

    // The composition service reads the stone before this transaction commits.
    @Transactional(propagation = Propagation.MANDATORY)
    fun complete(memberId: Long, id: Long, record: String?, requestedAt: Instant): Long {
        val date = businessDay.dateOf(requestedAt)
        val daily = ownedForUpdate(memberId, id)
        daily.requireDate(date)
        if (daily.status == DailyMissionStatus.COMPLETED) return daily.id

        daily.requireAssignableForCompletion()
        check(dailyMissions.completeAssigned(id, memberId, date, requestedAt) == 1)
        records.save(MissionRecord(daily.id, record?.trim()))
        events.publishEvent(
            DailyMissionCompleted(daily.id, daily.wishId, daily.memberId, daily.foundationElement.name, date),
        )
        return daily.id
    }

    private fun getOrAssign(memberId: Long, date: LocalDate): DailyMission =
        checkNotNull(transactions.execute {
            lockMember(memberId)
            dailyMissions.findFirstByMemberIdAndMissionDateOrderByDrawNoDesc(memberId, date)?.let { return@execute it }
            val wish = requireActiveWish(memberId)
            val element = profiles.requireByMemberId(memberId).calculation.lackingElement
            val mission = choose(memberId, date, element)
            dailyMissions.save(DailyMission(memberId, wish.id, mission.id, date, FiveElement.valueOf(wish.element)))
        })

    private fun choose(memberId: Long, date: LocalDate, element: FiveElement, excludedId: Long? = null): Mission {
        val candidates = missions.findAllByElementAndIsActiveTrue(element).filter { it.id != excludedId }
        if (candidates.isEmpty()) {
            val code = if (excludedId == null) MissionErrorCode.MISSION_CATALOG_EMPTY else MissionErrorCode.MISSION_REDRAW_NOT_ALLOWED
            throw DomainException(code)
        }
        val recent = dailyMissions.findRecentMissionIds(memberId, date.minusDays(properties.recentExcludeDays.toLong()), date)
        return candidates.filterNot { it.id in recent }.ifEmpty { candidates }.random()
    }

    private fun detail(daily: DailyMission): DailyMissionResponse {
        val mission = catalogEntry(daily)
        if (daily.sajuReason != null && daily.wishReason != null) return response(daily, mission)

        // Generate or load the fortune before locking the mission row. Fortune has its own transaction.
        val wish = requireActiveWish(daily.memberId)
        check(wish.id == daily.wishId)
        val fortune = fortunes.getOrCreate(daily.memberId, daily.missionDate)
        return checkNotNull(transactions.execute {
            val locked = ownedForUpdate(daily.memberId, daily.id)
            if (locked.sajuReason == null) {
                val reasons = explanation.generate(mission, wish, fortune, locked.missionDate)
                locked.saveReasons(reasons.sajuReason, reasons.wishReason)
            }
            response(locked, mission)
        })
    }

    private fun response(daily: DailyMission, mission: Mission) = DailyMissionResponse(
        daily.id, mission.title, daily.missionDate, daily.status, daily.drawNo,
        if (daily.drawNo == 1 && daily.status == DailyMissionStatus.ASSIGNED) 1 else 0,
        mission.element,
        mission.description, mission.durationMinutes, mission.recommendedTime, mission.illustrationUrl,
        checkNotNull(daily.sajuReason), checkNotNull(daily.wishReason),
    )

    private fun requireActiveWish(memberId: Long) =
        wishes.findActive(memberId) ?: throw DomainException(WishErrorCode.WISH_NOT_FOUND)

    private fun catalogEntry(daily: DailyMission): Mission = missions.findById(daily.missionId).orElseThrow()

    private fun lockMember(memberId: Long) {
        members.findByIdForUpdate(memberId) ?: throw DomainException(MissionErrorCode.MISSION_NOT_FOUND)
    }

    private fun ownedForUpdate(memberId: Long, id: Long): DailyMission =
        dailyMissions.findOwnedForUpdate(id, memberId) ?: throw DomainException(MissionErrorCode.MISSION_NOT_FOUND)
}
