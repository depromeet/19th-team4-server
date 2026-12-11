package com.moun.app.domain.wish.entity

import com.moun.app.domain.common.entity.BaseTimeEntity
import com.moun.app.domain.saju.calculation.ganji.FiveElement
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.LocalDate

@Entity
class Wish(
    val memberId: Long,
    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    val content: String,
    val startedOn: LocalDate,
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    val element: FiveElement,
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
) : BaseTimeEntity() {
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    var status: WishStatus = WishStatus.ACTIVE
        protected set

    @Column(insertable = false, updatable = false)
    val activeMemberId: Long? = null
}
