package com.moun.app.api.mission.service

import com.moun.app.api.fortune.service.DailyFortuneService
import com.moun.app.api.mission.config.MissionProperties
import com.moun.app.api.mission.dto.DailyMissionResponse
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
import com.moun.app.infra.ai.LlmException
import com.moun.app.infra.ai.LlmResponseException
import com.moun.app.support.error.DomainException
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionTemplate
import java.time.Instant
import java.time.LocalDate

@Service
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class DailyMissionService(
    private val members: MemberRepository,
    private val missions: MissionRepository,
    private val dailyMissions: DailyMissionRepository,
    private val records: MissionRecordRepository,
    private val wishes: WishService,
    private val generator: MissionGenerator,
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

    fun redraw(memberId: Long, id: Long): DailyMissionResponse =
        detail(getOrAssign(memberId, businessDay.today(), firstId = id))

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

    private fun getOrAssign(memberId: Long, date: LocalDate, firstId: Long? = null): DailyMission {
        transactions.execute {
            lockMember(memberId)
            existingDraw(memberId, date, firstId)
        }?.let { return it }

        val wish = requireActiveWish(memberId)
        val element = FiveElement.valueOf(wish.element)
        val recent = recentTitles(memberId, date)
        val candidate = try {
            generator.generate(element, date, recent)
        } catch (failure: LlmException) {
            // A concurrent request may have finished while this one was generating.
            transactions.execute {
                lockMember(memberId)
                existingDraw(memberId, date, firstId)
            }?.let { return it }
            throw failure
        }

        return checkNotNull(transactions.execute {
            lockMember(memberId)
            existingDraw(memberId, date, firstId)?.let { return@execute it }
            val active = requireActiveWish(memberId)
            check(active.id == wish.id && active.element == wish.element)
            // A request for an earlier business date can commit during generation.
            if (recentTitles(memberId, date).any { missionTitleKey(it) == missionTitleKey(candidate.title) }) {
                throw LlmResponseException(MissionGenerator.PURPOSE, "최근 개운법과 중복된 제목")
            }

            val previous = firstId?.let { ownedForUpdate(memberId, it) }
            if (previous != null) {
                check(previous.wishId == wish.id && previous.foundationElement == element)
                previous.replace()
            }
            val mission = missions.save(candidate)
            dailyMissions.save(DailyMission(memberId, wish.id, mission.id, date, element, drawNo = if (previous == null) 1 else 2))
        })
    }

    // Called with the member lock held. Taking the first draw's row lock also
    // serializes the redraw decision with completion.
    private fun existingDraw(memberId: Long, date: LocalDate, firstId: Long?): DailyMission? {
        if (firstId != null) {
            val first = ownedForUpdate(memberId, firstId)
            first.requireDate(date)
            if (first.drawNo == 1 && first.status == DailyMissionStatus.ASSIGNED) return null
            if (first.drawNo != 1 || first.status != DailyMissionStatus.REPLACED) {
                throw DomainException(MissionErrorCode.MISSION_REDRAW_NOT_ALLOWED)
            }
        }
        val latest = dailyMissions.findFirstByMemberIdAndMissionDateOrderByDrawNoDesc(memberId, date)
        return if (firstId == null) latest else checkNotNull(latest)
    }

    private fun recentTitles(memberId: Long, date: LocalDate): List<String> =
        dailyMissions.findRecentMissionTitles(memberId, date.minusDays(properties.recentExcludeDays.toLong()), date)

    private fun detail(initial: DailyMission): DailyMissionResponse {
        var daily = initial
        while (true) {
            val mission = catalogEntry(daily)
            if (daily.sajuReason != null && daily.status != DailyMissionStatus.REPLACED) return response(daily, mission)

            val reasons = if (daily.status == DailyMissionStatus.REPLACED) null else {
                val wish = requireActiveWish(daily.memberId)
                check(wish.id == daily.wishId)
                val fortune = fortunes.getOrCreate(daily.memberId, daily.missionDate)
                explanation.generate(mission, wish, fortune, daily.missionDate)
            }
            daily = checkNotNull(transactions.execute {
                val locked = ownedForUpdate(daily.memberId, daily.id)
                if (locked.status == DailyMissionStatus.REPLACED) {
                    return@execute dailyMissions.findFirstByMemberIdAndMissionDateOrderByDrawNoDesc(
                        locked.memberId, locked.missionDate,
                    )
                }
                if (locked.sajuReason == null) {
                    checkNotNull(reasons)
                    locked.saveReasons(reasons.sajuReason, reasons.wishReason)
                }
                locked
            })
        }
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
