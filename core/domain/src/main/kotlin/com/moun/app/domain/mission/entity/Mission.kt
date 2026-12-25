package com.moun.app.domain.mission.entity

import com.moun.app.domain.saju.calculation.ganji.FiveElement
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import org.hibernate.annotations.CreationTimestamp
import java.time.LocalDateTime

@Entity
class Mission(
    @Enumerated(EnumType.STRING)
    val element: FiveElement,
    val title: String,
    @Column(columnDefinition = "text")
    val description: String,
    val code: String? = null,
    val tone: String? = null,
    val means: String? = null,
    val writerHint: String? = null,
    val durationMinutes: Int? = null,
    val recommendedTime: String? = null,
    val retiredAt: LocalDateTime? = null,
    val illustrationUrl: String? = null,
    val isActive: Boolean = true,
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
) {
    @org.hibernate.annotations.UpdateTimestamp
    lateinit var updatedAt: LocalDateTime
        protected set

    @CreationTimestamp
    @Column(updatable = false)
    lateinit var createdAt: LocalDateTime
        protected set
}
