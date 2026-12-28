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
 * @property timeScores 시간대 점수 JSON. LLM_V1은 구간 이름과 점수의 맵이다. ENGINE_V2는 읽지 않고, 새 행은 `{}`이며
 *   [analysis] 칸이 생기기 앞에 만든 행은 엔진의 time_scores다
 * @property resultFormat 응답 모양. 지금 설정이 아니라 이 값으로 응답을 고른다
 * @property engineSnapshot 엔진이 그때 준 응답 원문(saju.today)과 엔진 판. 보관만 하고 [analysis]가 빈 행만 이 칸에서 읽는다. LLM_V1이면 null
 * @property analysis ENGINE_V2가 만들 때 굳힌 그날의 사주 분석(서버가 정한 모양). 읽을 때 이 칸만 쓴다. LLM_V1과 이 칸을 더하기 앞에 만든 행은 null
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
    val engineSnapshot: String? = null,
    @JdbcTypeCode(SqlTypes.JSON)
    val analysis: String? = null,
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
) : BaseTimeEntity()
