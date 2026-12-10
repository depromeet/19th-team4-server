package com.moun.app.domain.common.entity

import jakarta.persistence.Column
import jakarta.persistence.MappedSuperclass
import org.hibernate.annotations.CreationTimestamp
import org.hibernate.annotations.UpdateTimestamp
import java.time.LocalDateTime

@MappedSuperclass
abstract class BaseTimeEntity {
    @CreationTimestamp
    @Column(updatable = false)
    lateinit var createdAt: LocalDateTime
        protected set

    @UpdateTimestamp
    lateinit var updatedAt: LocalDateTime
        protected set
}
