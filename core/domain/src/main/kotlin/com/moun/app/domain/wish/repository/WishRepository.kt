package com.moun.app.domain.wish.repository

import com.moun.app.domain.wish.entity.Wish
import org.springframework.data.jpa.repository.JpaRepository

interface WishRepository : JpaRepository<Wish, Long> {
    fun findByActiveMemberId(memberId: Long): Wish?
}
