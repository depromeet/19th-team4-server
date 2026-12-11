package com.moun.app.support.error

import kotlin.test.Test
import kotlin.test.assertEquals

class CommonErrorCodeTest {
    @Test
    fun `모든 상수의 코드는 상수 이름과 같다`() {
        CommonErrorCode.entries.forEach {
            assertEquals(it.name, it.code)
        }
    }

    @Test
    fun `상수마다 코드 문자열과 분류가 정해진 값과 같다`() {
        val expected = mapOf(
            "INVALID_INPUT" to ErrorType.INVALID_INPUT,
            "MISSING_ACCESS_TOKEN" to ErrorType.UNAUTHENTICATED,
            "INVALID_ACCESS_TOKEN" to ErrorType.UNAUTHENTICATED,
            "FORBIDDEN" to ErrorType.FORBIDDEN,
            "NOT_FOUND" to ErrorType.NOT_FOUND,
            "INTERNAL_ERROR" to ErrorType.INTERNAL,
        )

        assertEquals(expected, CommonErrorCode.entries.associate { it.code to it.type })
    }
}
