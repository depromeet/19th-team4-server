package com.moun.app.support.error

interface ErrorCode {
    val code: String

    val message: String

    val type: ErrorType
}
