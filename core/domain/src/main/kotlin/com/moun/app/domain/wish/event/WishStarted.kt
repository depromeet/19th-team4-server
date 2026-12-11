package com.moun.app.domain.wish.event

import java.time.LocalDate

data class WishStarted(
    val wishId: Long,
    val memberId: Long,
    val element: String,
    val date: LocalDate,
)
