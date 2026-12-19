package com.moun.app.domain.saju.entity

/**
 * 저장한 사주 분석과 오늘의 운세 결과의 모양.
 *
 * 응답 모양은 지금 설정이 아니라 저장할 때의 형식이 정한다. 경로를 되돌려도 이미 만든 결과는 만든 모양대로 읽어야 하기 때문이다.
 */
enum class ResultFormat {
    /** LLM과 서버 규칙으로 만든 결과 */
    LLM_V1,

    /** 사주 엔진(온톨로지)의 원본을 그대로 담은 결과 */
    ENGINE_V2,
}
