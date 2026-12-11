package com.moun.app.domain.fortune.entity

import com.moun.app.domain.common.entity.BaseTimeEntity
import com.moun.app.domain.saju.calculation.port.DailyFortuneText
import jakarta.persistence.Embedded
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.LocalDate

@Entity
class DailyFortune(
    val memberId: Long,
    val fortuneDate: LocalDate,
    val dayGanji: String,
    @JdbcTypeCode(SqlTypes.JSON)
    val timeScores: Map<String, Int>,
    @Embedded
    val text: DailyFortuneText,
    val calculationEngine: String,
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
) : BaseTimeEntity()
