package com.moun.app.domain.auth.repository

import com.moun.app.domain.auth.entity.SocialAccount
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query

interface SocialAccountRepository : JpaRepository<SocialAccount, Long> {
    fun findByProviderAndProviderUserId(provider: String, providerUserId: String): SocialAccount?

    fun findByMemberId(memberId: Long): SocialAccount?

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM SocialAccount s WHERE s.memberId = :memberId")
    fun deleteByMemberId(memberId: Long): Int
}
