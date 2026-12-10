package com.moun.app.domain.auth.repository

import com.moun.app.domain.auth.entity.SocialAccount
import org.springframework.data.jpa.repository.JpaRepository

interface SocialAccountRepository : JpaRepository<SocialAccount, Long> {
    fun findByProviderAndProviderUserId(provider: String, providerUserId: String): SocialAccount?
}
