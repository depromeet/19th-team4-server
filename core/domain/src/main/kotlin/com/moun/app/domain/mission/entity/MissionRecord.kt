package com.moun.app.domain.mission.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import org.hibernate.annotations.CreationTimestamp
import java.time.LocalDateTime

@Entity
class MissionRecord(
    val dailyMissionId: Long,
    @Column(length = 50)
    val content: String?,
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
) {
    init {
        require(content?.length?.let { it in 1..50 } != false)
    }

    @CreationTimestamp
    @Column(updatable = false)
    lateinit var createdAt: LocalDateTime
        protected set
}
