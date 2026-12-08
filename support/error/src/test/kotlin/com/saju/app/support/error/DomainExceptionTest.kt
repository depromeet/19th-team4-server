package com.saju.app.support.error

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

class DomainExceptionTest {
    @Test
    fun `메시지를 넘기지 않으면 에러 코드의 기본 메시지를 쓴다`() {
        val exception = DomainException(CommonErrorCode.NOT_FOUND)

        assertSame(CommonErrorCode.NOT_FOUND, exception.errorCode)
        assertEquals(CommonErrorCode.NOT_FOUND.message, exception.message)
        assertNull(exception.cause)
    }

    @Test
    fun `넘긴 메시지와 원인 예외를 그대로 담는다`() {
        val cause = IllegalStateException("외부 호출 실패")

        val exception = DomainException(CommonErrorCode.INTERNAL_ERROR, "memberId=42", cause)

        assertSame(CommonErrorCode.INTERNAL_ERROR, exception.errorCode)
        assertEquals("memberId=42", exception.message)
        assertSame(cause, exception.cause)
    }

    @Test
    fun `원인 예외만 넘기면 메시지는 에러 코드의 기본 메시지다`() {
        val cause = IllegalStateException("외부 호출 실패")

        val exception = DomainException(CommonErrorCode.INTERNAL_ERROR, cause = cause)

        assertEquals(CommonErrorCode.INTERNAL_ERROR.message, exception.message)
        assertSame(cause, exception.cause)
    }

    @Test
    fun `문자열로 바꾸면 에러 코드를 함께 담는다`() {
        val exception = DomainException(CommonErrorCode.NOT_FOUND, "memberId=42")

        assertEquals("${DomainException::class.java.name}: [NOT_FOUND] memberId=42", exception.toString())
    }
}
