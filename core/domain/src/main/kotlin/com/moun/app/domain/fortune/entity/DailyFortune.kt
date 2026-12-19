package com.moun.app.domain.fortune.entity

import com.moun.app.domain.common.entity.BaseTimeEntity
import com.moun.app.domain.saju.calculation.port.DailyFortuneText
import com.moun.app.domain.saju.entity.ResultFormat
import jakarta.persistence.Embedded
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.LocalDate

/**
 * 회원의 하루 운세. 하루에 한 번 만들고 다시 만들지 않는다.
 *
 * @property timeScores 시간대 점수 JSON. 모양은 [resultFormat]이 정한다(LLM_V1은 구간 이름과 점수의 맵, ENGINE_V2는 엔진의 time_scores)
 * @property resultFormat 응답 모양. 지금 설정이 아니라 이 값으로 응답을 고른다
 * @property engineResult 엔진 원본(saju.today 결과와 엔진 판). LLM_V1이면 null
 */
@Entity
class DailyFortune(
    val memberId: Long,
    val fortuneDate: LocalDate,
    val dayGanji: String,
    @JdbcTypeCode(SqlTypes.JSON)
    val timeScores: String,
    @Embedded
    val text: DailyFortuneText,
    val calculationEngine: String,
    @Enumerated(EnumType.STRING)
    val resultFormat: ResultFormat = ResultFormat.LLM_V1,
    @JdbcTypeCode(SqlTypes.JSON)
    val engineResult: String? = null,
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
) : BaseTimeEntity()
