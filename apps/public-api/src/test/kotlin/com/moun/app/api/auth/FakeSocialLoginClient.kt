package com.moun.app.api.auth

import com.moun.app.client.sociallogin.SocialCredential
import com.moun.app.client.sociallogin.SocialLoginClient
import com.moun.app.client.sociallogin.SocialProvider
import com.moun.app.client.sociallogin.SocialUser
import com.moun.app.client.sociallogin.error.SocialAccountMismatchException
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.util.concurrent.CopyOnWriteArrayList

class FakeSocialLoginClient(
    override val provider: SocialProvider,
) : SocialLoginClient {
    var providerUserId = DEFAULT_USER_ID
    var failure: RuntimeException? = null

    @Volatile
    var unlinkCalls = 0
        private set

    @Volatile
    var calledInTransaction = false
        private set
    val unlinked: MutableList<String> = CopyOnWriteArrayList()

    override fun authenticate(credential: SocialCredential): SocialUser {
        failure?.let { throw it }
        return SocialUser(provider, providerUserId)
    }

    override fun unlink(credential: SocialCredential, providerUserId: String) {
        unlinkCalls++
        calledInTransaction = calledInTransaction || TransactionSynchronizationManager.isActualTransactionActive()
        failure?.let { throw it }
        if (this.providerUserId != providerUserId) throw SocialAccountMismatchException(provider)
        unlinked += providerUserId
    }

    fun reset() {
        providerUserId = DEFAULT_USER_ID
        failure = null
        unlinkCalls = 0
        calledInTransaction = false
        unlinked.clear()
    }

    private companion object {
        const val DEFAULT_USER_ID = "user-1"
    }
}
