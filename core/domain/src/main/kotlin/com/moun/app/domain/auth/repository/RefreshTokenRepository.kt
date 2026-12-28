package com.moun.app.domain.auth.repository

import com.moun.app.domain.auth.entity.RefreshToken
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

interface RefreshTokenRepository : JpaRepository<RefreshToken, Long> {
    fun findByTokenHash(tokenHash: String): RefreshToken?

    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM RefreshToken r WHERE r.tokenHash = :tokenHash")
    fun deleteByTokenHash(tokenHash: String): Int

    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
        "UPDATE RefreshToken r " +
            "SET r.tokenHash = :newTokenHash, r.expiresAt = :expiresAt, r.updatedAt = :updatedAt " +
            "WHERE r.tokenHash = :currentTokenHash",
    )
    fun rotate(
        currentTokenHash: String,
        newTokenHash: String,
        expiresAt: LocalDateTime,
        updatedAt: LocalDateTime,
    ): Int

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM RefreshToken r WHERE r.memberId = :memberId")
    fun deleteByMemberId(memberId: Long): Int
}
