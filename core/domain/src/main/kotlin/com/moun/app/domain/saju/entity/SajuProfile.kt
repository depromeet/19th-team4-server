package com.moun.app.domain.saju.entity

import com.moun.app.domain.common.entity.BaseTimeEntity
import jakarta.persistence.Entity
import jakarta.persistence.Id

/**
 * 회원의 사주 정보. 변경되지 않는 완료 분석을 가리켜 입력과 결과를 함께 읽는다.
 * 최신 수정만 현재 분석이 될 수 있으며, 처음 가져온 분석 ID는 재요청을 식별하기 위해 보존한다.
 */
@Entity
class SajuProfile(
    @Id
    val memberId: Long,
    val claimedAnalysisId: Long,
    analysisId: Long,
) : BaseTimeEntity() {
    val currentAnalysisId: Long = analysisId
    val latestEditId: Long? = null
}
