package com.moun.app.api.composition.wish

import com.moun.app.api.stone.dto.StoneResponse
import com.moun.app.api.stone.service.StoneFoundationService
import com.moun.app.api.wish.service.WishService
import com.moun.app.api.wish.service.WishView
import org.springframework.stereotype.Service

@Service
class WishCreationService(
    private val wishes: WishService,
    private val stones: StoneFoundationService,
) {
    fun start(memberId: Long, content: String): WishCreationResponse {
        val wish = wishes.start(memberId, content)
        return WishCreationResponse(wish, stones.getFoundation(wish.id, memberId))
    }
}

data class WishCreationResponse(
    val wish: WishView,
    val foundationStone: StoneResponse,
)
