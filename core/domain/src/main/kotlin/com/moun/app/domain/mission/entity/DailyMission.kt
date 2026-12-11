package com.moun.app.domain.mission.entity

import com.moun.app.domain.mission.error.MissionErrorCode
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import com.moun.app.support.error.DomainException
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import org.hibernate.annotations.CreationTimestamp
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

@Entity
class DailyMission(
    val memberId: Long,
    val wishId: Long,
    val missionId: Long,
    val missionDate: LocalDate,
    @Enumerated(EnumType.STRING)
    val foundationElement: FiveElement,
    val drawNo: Int = 1,
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
) {
    @Enumerated(EnumType.STRING)
    var status: DailyMissionStatus = DailyMissionStatus.ASSIGNED
        protected set

    @Column(columnDefinition = "text")
    var sajuReason: String? = null
        protected set

    @Column(columnDefinition = "text")
    var wishReason: String? = null
        protected set

    var completedAt: Instant? = null
        protected set

    @CreationTimestamp
    @Column(updatable = false)
    lateinit var createdAt: LocalDateTime
        protected set

    fun requireDate(date: LocalDate) {
        if (missionDate != date) throw DomainException(MissionErrorCode.MISSION_NOT_TODAY)
    }

    fun replace() {
        if (status != DailyMissionStatus.ASSIGNED || drawNo != 1) {
            throw DomainException(MissionErrorCode.MISSION_REDRAW_NOT_ALLOWED)
        }
        status = DailyMissionStatus.REPLACED
    }

    fun saveReasons(saju: String, wish: String) {
        check(sajuReason == null && wishReason == null)
        require(saju.isNotBlank() && wish.isNotBlank())
        sajuReason = saju
        wishReason = wish
    }

    fun requireAssignableForCompletion() {
        if (status != DailyMissionStatus.ASSIGNED) {
            throw DomainException(MissionErrorCode.MISSION_COMPLETE_NOT_ALLOWED)
        }
    }
}
