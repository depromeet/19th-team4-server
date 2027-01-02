package com.moun.app.api.mission.service

import com.moun.app.api.fortune.writer.MissionWritingBlock
import com.moun.app.api.fortune.writer.WishLinkRequest
import com.moun.app.api.fortune.writer.WishLinkResult
import com.moun.app.api.fortune.writer.WishLinkTextSource
import com.moun.app.domain.wish.repository.WishRepository
import org.springframework.beans.factory.ObjectProvider
import org.slf4j.LoggerFactory
import com.moun.app.api.mission.config.MissionProperties
import com.moun.app.api.mission.dto.MissionDetail
import com.moun.app.api.mission.dto.WrittenReason
import com.moun.app.api.mission.dto.WishReason
import com.moun.app.api.mission.dto.DailyMissionResponse
import com.moun.app.api.wish.service.WishService
import com.moun.app.domain.common.time.BusinessDay
import com.moun.app.domain.member.repository.MemberRepository
import com.moun.app.domain.mission.entity.DailyMission
import com.moun.app.domain.mission.entity.DailyMissionStatus
import com.moun.app.domain.mission.entity.MissionSnapshot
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
import java.nio.ByteBuffer
import java.security.MessageDigest
import com.moun.app.infra.ai.LlmException
import com.moun.app.infra.ai.LlmResponseException
import java.time.Instant
import java.time.LocalDate

@Service
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class DailyMissionService(
    private val writer: ObjectProvider<WishLinkTextSource>,
    private val wishRepository: WishRepository,
    private val generator: MissionGenerator,
    private val fortunes: com.moun.app.api.fortune.service.DailyFortuneService,
    private val explanation: MissionExplanationGenerator,
    private val keys: MissionKeyReader,
    private val members: MemberRepository,
    private val missions: MissionRepository,
    private val dailyMissions: DailyMissionRepository,
    private val records: MissionRecordRepository,
    private val wishes: WishService,
    private val events: ApplicationEventPublisher,
    private val transactions: TransactionTemplate,
    private val properties: MissionProperties,
    private val businessDay: BusinessDay,
) {
    fun getOrAssignSummary(memberId: Long, missionDate: LocalDate): DailyMissionSummary {
        val daily = getOrAssign(memberId, missionDate)
        return DailyMissionSummary(daily.id, assignedContent(daily).title, daily.missionDate, daily.status, daily.foundationElement)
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
        if (!properties.poolEnabled) return assignGenerated(memberId, date, firstId)
        val tone = keys.readTone(memberId, date)
        var firstRequest: WishLinkRequest? = null
        val assignment = checkNotNull(transactions.execute {
            lockMember(memberId)
            existingDraw(memberId, date, firstId)?.let { return@execute it }
            val wish = requireActiveWish(memberId)
            val element = FiveElement.valueOf(wish.element)
            val previous = firstId?.let { ownedForUpdate(memberId, it) }
            val drawNo = (previous?.drawNo ?: 0) + 1
            val history = dailyMissions.findByMemberIdAndMissionDateBetween(
                memberId, date.minusDays(properties.recentExcludeDays.toLong()), date,
            )
            val lastSeen = history.groupBy { it.missionId }.mapValues { (_, rows) -> rows.maxOf { it.missionDate } }
            val pool = missions.findByElementAndIsActiveTrueOrderByCode(element).filter {
                lastSeen[it.id] != date && MissionReasonTemplates.supports(it)
            }
            if (pool.isEmpty() && previous != null) throw DomainException(MissionErrorCode.MISSION_REDRAW_NOT_ALLOWED)
            check(pool.isNotEmpty()) { "활성 미션 풀이 비어 있습니다 ($element)" }
            val unseen = pool.filter { it.id !in lastSeen }
            val preferred = unseen.filter { tone == null || it.tone == tone || it.tone == "ANY" }
            val (relaxation, candidates) = when {
                preferred.isNotEmpty() -> "NONE" to preferred
                unseen.isNotEmpty() -> "TONE" to unseen
                else -> {
                    val oldest = pool.minOf { lastSeen.getValue(it.id) }
                    "RECENT" to pool.filter { lastSeen[it.id] == oldest }
                }
            }
            val hash = MessageDigest.getInstance("SHA-256").digest("$memberId:$date:$drawNo".toByteArray())
            val index = java.lang.Long.remainderUnsigned(ByteBuffer.wrap(hash).long, candidates.size.toLong())
            val mission = candidates[index.toInt()]
            val time = when (element) {
                FiveElement.WOOD -> "아침"
                FiveElement.FIRE, FiveElement.EARTH -> "낮"
                FiveElement.METAL -> "저녁"
                FiveElement.WATER -> "밤"
            }
            previous?.replace()
            val reasonTone = tone.takeIf { properties.keySource == "engine" && relaxation == "NONE" }
            val dailyMission = DailyMission(
                memberId = memberId,
                wishId = wish.id,
                missionId = mission.id,
                snapshot = MissionSnapshot.from(mission),
                missionDate = date,
                foundationElement = element,
                sajuReason = MissionReasonTemplates.render(mission, time, reasonTone),
                relaxation = relaxation,
                dayTone = tone,
                recommendedTime = time,
                drawNo = drawNo,
            )
            dailyMissions.save(dailyMission).also { daily ->
                if (drawNo == 1) firstRequest = writingRequest(daily, assignedContent(daily), wish.content)
            }
        })
        firstRequest?.let { request ->
            try {
                writer.ifAvailable?.prepare(request)
            } catch (failure: Exception) {
                LoggerFactory.getLogger(javaClass).warn("미션 소원 연결 글 준비 실패", failure)
            }
        }
        return assignment
    }

    private fun assignGenerated(memberId: Long, date: LocalDate, firstId: Long?): DailyMission {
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
            dailyMissions.save(
                DailyMission(
                    memberId, wish.id, mission.id, date, element,
                    drawNo = (previous?.drawNo ?: 0) + 1,
                    snapshot = MissionSnapshot.from(mission),
                ),
            )
        })
    }

    private fun recentTitles(memberId: Long, date: LocalDate): List<String> =
        dailyMissions.findRecentMissionTitles(memberId, date.minusDays(properties.recentExcludeDays.toLong()), date)

    // Called with the member lock held. Taking the first draw's row lock also
    // serializes the redraw decision with completion.
    private fun existingDraw(memberId: Long, date: LocalDate, firstId: Long?): DailyMission? {
        if (firstId != null) {
            val first = ownedForUpdate(memberId, firstId)
            first.requireDate(date)
            if (first.drawNo <= properties.redraw.maxPerDay && first.status == DailyMissionStatus.ASSIGNED) return null
            if (first.status != DailyMissionStatus.REPLACED) {
                throw DomainException(MissionErrorCode.MISSION_REDRAW_NOT_ALLOWED)
            }
        }
        val latest = dailyMissions.findFirstByMemberIdAndMissionDateOrderByDrawNoDesc(memberId, date)
        return if (firstId == null) latest else checkNotNull(latest)
    }

    private fun writingRequest(daily: DailyMission, mission: MissionSnapshot, wishContent: String) = WishLinkRequest(
        daily.memberId, daily.missionDate, daily.drawNo, daily.wishId, wishContent, requireNotNull(mission.code),
        MissionWritingBlock(mission.title, mission.description, requireNotNull(mission.means), mission.element.name, mission.writerHint),
    )

    private fun detail(initial: DailyMission): DailyMissionResponse {
        var daily = initial
        while (true) {
            val mission = assignedContent(daily)
            val needsLegacyReason = !properties.poolEnabled && daily.wishReason == null
            if ((mission.code == null && daily.sajuReason == null) || needsLegacyReason) {
                val content = wishRepository.findById(daily.wishId).orElseThrow().content
                val fortune = fortunes.getOrCreate(daily.memberId, daily.missionDate)
                val reasons = explanation.generate(mission, content, fortune, daily.missionDate)
                daily = checkNotNull(transactions.execute {
                    val locked = ownedForUpdate(daily.memberId, daily.id)
                    if (locked.status == DailyMissionStatus.REPLACED) {
                        return@execute dailyMissions.findFirstByMemberIdAndMissionDateOrderByDrawNoDesc(daily.memberId, daily.missionDate)
                    }
                    if (locked.sajuReason == null) {
                        locked.saveGeneratedReasons(reasons.sajuReason, reasons.wishReason)
                    } else if (locked.wishReason == null) {
                        // A pool assignment can survive a rollback with its written reason already stored.
                        locked.saveWishReason(reasons.wishReason)
                    }
                    locked
                })
                continue
            }
            val stored = daily.wishReason
            if (stored != null) return response(daily, mission, WishReason(stored, "AI", "READY"))
            val source = writer.ifAvailable ?: return response(daily, mission, WishReason(null, null, "NONE"))
            val content = wishRepository.findById(daily.wishId).orElseThrow().content
            val result = try {
                source.find(writingRequest(daily, mission, content))
            } catch (failure: Exception) {
                LoggerFactory.getLogger(javaClass).warn("미션 소원 연결 글 조회 실패", failure)
                WishLinkResult.Failed
            }
            val updated = checkNotNull(transactions.execute {
                val locked = ownedForUpdate(daily.memberId, daily.id)
                if (locked.status == DailyMissionStatus.REPLACED) {
                    return@execute dailyMissions.findFirstByMemberIdAndMissionDateOrderByDrawNoDesc(daily.memberId, daily.missionDate)
                }
                if (result is WishLinkResult.Ready && locked.wishReason == null) locked.saveWishReason(result.text)
                locked
            })
            if (updated.id != daily.id) {
                daily = updated
                continue
            }
            val reason = updated.wishReason?.let { WishReason(it, "AI", "READY") } ?: when (result) {
                WishLinkResult.Preparing -> WishReason(null, null, "PREPARING")
                WishLinkResult.None -> WishReason(null, null, "NONE")
                else -> WishReason(null, null, "FAILED")
            }
            return response(updated, mission, reason)
        }
    }

    private fun response(daily: DailyMission, mission: MissionSnapshot, reason: WishReason) = DailyMissionResponse(
        daily.id, daily.missionDate, daily.status, daily.drawNo,
        if (daily.status == DailyMissionStatus.ASSIGNED) (properties.redraw.maxPerDay - daily.drawNo + 1).coerceAtLeast(0) else 0,
        MissionDetail(mission.code, mission.title, mission.element, mission.description, mission.durationMinutes, daily.recommendedTime ?: mission.recommendedTime, mission.illustrationUrl),
        WrittenReason(requireNotNull(daily.sajuReason), if (mission.code == null) "AI" else "WRITTEN"), reason,
    )

    private fun requireActiveWish(memberId: Long) =
        wishes.findActive(memberId) ?: throw DomainException(WishErrorCode.WISH_NOT_FOUND)

    private fun assignedContent(daily: DailyMission): MissionSnapshot =
        daily.snapshot ?: MissionSnapshot.from(missions.findById(daily.missionId).orElseThrow())

    private fun lockMember(memberId: Long) {
        members.findActiveByIdForUpdate(memberId) ?: throw DomainException(MissionErrorCode.MISSION_NOT_FOUND)
    }

    private fun ownedForUpdate(memberId: Long, id: Long): DailyMission =
        dailyMissions.findOwnedForUpdate(id, memberId) ?: throw DomainException(MissionErrorCode.MISSION_NOT_FOUND)
}
