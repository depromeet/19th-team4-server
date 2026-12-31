package com.moun.app.domain.member.entity

import com.moun.app.domain.common.entity.BaseTimeEntity
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import java.time.LocalDateTime

@Entity
class Member(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
) : BaseTimeEntity() {
    var withdrawnAt: LocalDateTime? = null
        protected set

    fun withdraw(now: LocalDateTime) {
        check(withdrawnAt == null) { "이미 탈퇴한 회원: id=$id" }
        withdrawnAt = now
    }
}
