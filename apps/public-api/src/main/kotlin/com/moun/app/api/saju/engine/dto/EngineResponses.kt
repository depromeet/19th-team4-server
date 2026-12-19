package com.moun.app.api.saju.engine.dto

import io.swagger.v3.oas.annotations.media.Schema

/*
 * 오늘의 운세가 쓰는 엔진 결과 응답 칸.
 * 엔진 원본을 흘려보내지 않고 서버가 다시 만든다. 이름은 엔진 칸을 camelCase로 바꾼 것이고 뜻은 같다.
 */

@Schema(description = "엔진 어휘 값. id로 판단하고 label은 보여 주기만 한다. 모르는 id도 label로 보여 줄 수 있다")
data class VocabularyTerm(
    @field:Schema(example = "saju:sipsin/jeongin")
    val id: String,
    @field:Schema(example = "정인")
    val label: String,
)

@Schema(description = "정해지지 않은 칸. 그 칸은 null이고 \"없음\"이나 0으로 그리지 않는다")
data class OnHoldResponse(
    @field:Schema(description = "결과에서 점으로 이은 칸 경로(API 이름)", example = "hero.goodMonth")
    val field: String,
    @field:Schema(description = "보류 까닭(예: time_unknown, boundary_jeolip). 늘 수 있다")
    val reasons: List<String>,
    @field:Schema(description = "true면 칸의 일부만 보류했고 정해진 부분은 값이 있다")
    val partial: Boolean,
)

@Schema(description = "결과에 붙는 알림. 글은 sentences에서 sentenceKeys로 찾고, screenTextKeys는 앱이 가진 화면 문구다")
data class NoticeResponse(
    val id: String,
    @field:Schema(description = "알림이 걸린 칸 경로(API 이름)")
    val fields: List<String>,
    val sentenceKeys: List<String>,
    val screenTextKeys: List<String>,
)
