package com.moun.app.api.wish.service

import java.time.LocalDate

data class WishView(
    val id: Long,
    val memberId: Long,
    val content: String,
    val startedOn: LocalDate,
    val element: String,
)
