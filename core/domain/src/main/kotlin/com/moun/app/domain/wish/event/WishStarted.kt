package com.moun.app.domain.wish.event

import java.time.LocalDate

/** @property dayStem 회원 사주의 일간(천간 이름, 예: `GAP`). 주춧돌 이미지를 고른다 */
data class WishStarted(
    val wishId: Long,
    val memberId: Long,
    val element: String,
    val date: LocalDate,
    val dayStem: String?,
)
