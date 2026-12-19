package com.moun.app.domain.saju.entity

import com.moun.app.domain.common.entity.BaseTimeEntity
import com.moun.app.domain.saju.input.ConcernCategory
import com.moun.app.domain.saju.input.SajuInputSnapshot
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.LocalDateTime

/**
 * 로그인 전 분석 또는 회원의 수정 분석 한 건. 프론트가 만든 요청 키 하나에 한 행이다.
 *
 * 같은 키로 여러 요청이 동시에 올 수 있어 상태는 엔티티를 고쳐 저장하지 않고
 * [com.moun.app.domain.saju.repository.SajuAnalysisRepository]의 조건부 UPDATE로만 바꾼다.
 *
 * @property memberId 분석을 가져갔거나 수정을 요청한 회원. 로그인 전 분석을 가져가기 전에는 null
 * @property attempt 몇 번째 실행인지. 다시 시작할 때마다 1 늘고, 실행은 자기 번호가 최신일 때만 결과를 쓴다
 * @property concernCategory 고민 분야. 건너뛰면 null
 * @property targetYear 풀이 대상 연도
 * @property result 분석 결과 JSON. 끝나기 전에는 null
 * @property resultFormat [result]의 모양. 응답은 이 값으로 고른다
 * @property startedAt 지금 실행이 시작한 시각. 오래된 PENDING을 찾을 때 쓴다
 */
@Entity
class SajuAnalysis(
    val requestKey: String,
    @Enumerated(EnumType.STRING)
    val concernCategory: ConcernCategory?,
    val targetYear: Int,
    @JdbcTypeCode(SqlTypes.JSON)
    val inputSnapshot: SajuInputSnapshot,
    startedAt: LocalDateTime,
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
    memberId: Long? = null,
) : BaseTimeEntity() {
    var memberId: Long? = memberId
        protected set

    @Enumerated(EnumType.STRING)
    var status: AnalysisStatus = AnalysisStatus.PENDING
        protected set

    var attempt: Int = 1
        protected set

    @JdbcTypeCode(SqlTypes.JSON)
    var result: String? = null
        protected set

    @Enumerated(EnumType.STRING)
    var resultFormat: ResultFormat = ResultFormat.LLM_V1
        protected set

    var startedAt: LocalDateTime = startedAt
        protected set

    var completedAt: LocalDateTime? = null
        protected set
}
