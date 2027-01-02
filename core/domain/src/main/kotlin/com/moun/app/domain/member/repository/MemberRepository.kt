package com.moun.app.domain.member.repository

import com.moun.app.domain.member.entity.Member
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query

interface MemberRepository : JpaRepository<Member, Long> {
    @Query("SELECT COUNT(m) > 0 FROM Member m WHERE m.id = :id AND m.withdrawnAt IS NULL")
    fun existsActiveById(id: Long): Boolean

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM Member m WHERE m.id = :id AND m.withdrawnAt IS NULL")
    fun findActiveByIdForUpdate(id: Long): Member?
}
