package com.moun.app.domain.saju.entity

enum class AnalysisStatus {
    /** 계산 중 */
    PENDING,

    /** 끝나서 결과가 있다 */
    COMPLETED,

    /** 실패했다. 같은 요청 키로 다시 요청하면 다시 시작한다 */
    FAILED,
}
