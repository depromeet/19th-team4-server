package com.moun.app.client.sociallogin

import org.springframework.stereotype.Component

@Component
class SocialLoginClients(clients: List<SocialLoginClient>) {
    private val clientsByProvider: Map<SocialProvider, SocialLoginClient> = clients.associateBy { it.provider }

    init {
        val duplicated = clients.groupBy { it.provider }.filterValues { it.size > 1 }.keys
        require(duplicated.isEmpty()) { "구현체가 둘 이상인 SocialProvider: $duplicated" }
        val missing = SocialProvider.entries - clientsByProvider.keys
        require(missing.isEmpty()) { "구현체가 없는 SocialProvider: $missing" }
    }

    fun get(provider: SocialProvider): SocialLoginClient = clientsByProvider.getValue(provider)
}
