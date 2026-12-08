package com.saju.app.support.error

class DomainException(
    val errorCode: ErrorCode,
    message: String = errorCode.message,
    cause: Throwable? = null,
) : RuntimeException(message, cause) {
    override fun toString(): String = "${javaClass.name}: [${errorCode.code}] $message"
}
