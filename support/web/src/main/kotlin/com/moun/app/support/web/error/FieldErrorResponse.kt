package com.moun.app.support.web.error

/**
 * `INVALID_INPUT` 응답에서 틀린 필드 하나.
 *
 * 요청 값(rejectedValue)은 담지 않는다. 이름, 생년월일 같은 값이 응답에 다시 나오지 않게 한다.
 */
data class FieldErrorResponse(
    /** 요청의 필드 경로. 중첩되면 `profile.birthDate`, 배열이면 `items[0].name` */
    val field: String,
    val reason: String,
)
