package com.moun.app.support.web.response

/**
 * 성공 응답 body. Controller가 명시적으로 돌려준다.
 *
 * HTTP status는 [status]를 따른다([ApiResultStatusAdvice]). 그래서 Controller에 `@ResponseStatus`를 따로 붙이지 않는다.
 * Swagger의 `@ApiResponse` 어노테이션과 이름이 겹치지 않게 `ApiResult`로 짓는다.
 */
data class ApiResult<T>(
    val status: Int,
    val data: T?,
) {
    companion object {
        fun <T> ok(data: T): ApiResult<T> = ApiResult(200, data)

        /** 응답할 내용이 없는 성공. 204 대신 200과 `data: null`로 응답한다 */
        fun ok(): ApiResult<Unit> = ApiResult(200, null)

        fun <T> created(data: T): ApiResult<T> = ApiResult(201, data)

        /** 요청을 받아 두고 나중에 처리하는 경우 */
        fun <T> accepted(data: T): ApiResult<T> = ApiResult(202, data)
    }
}
