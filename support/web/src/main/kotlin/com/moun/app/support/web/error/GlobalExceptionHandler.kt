package com.moun.app.support.web.error

import com.moun.app.support.error.CommonErrorCode
import com.moun.app.support.error.DomainException
import org.slf4j.LoggerFactory
import org.springframework.beans.TypeMismatchException
import org.springframework.core.MethodParameter
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatusCode
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.validation.FieldError
import org.springframework.validation.method.ParameterErrors
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.context.request.ServletWebRequest
import org.springframework.web.context.request.WebRequest
import org.springframework.web.method.annotation.HandlerMethodValidationException
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler
import org.springframework.web.servlet.resource.NoResourceFoundException
import tools.jackson.databind.DatabindException
import tools.jackson.module.kotlin.KotlinInvalidNullException

/**
 * Controller 안에서 난 예외를 [ApiErrorResponse]로 바꾼다.
 *
 * - [DomainException]: `ErrorType`에 맞는 status와 그 코드
 * - Spring MVC 예외: Spring이 정한 status는 그대로 두고 body만 바꾼다. 요청 형식 오류는 `errors`를 채운다
 * - 그 밖의 예외: 500 `INTERNAL_ERROR`. `require`, `check` 실패(`IllegalArgumentException` 등)도 버그로 보고 여기로 온다
 *
 * 4xx 로그에는 요청 값이 들어 있을 수 있는 예외 메시지를 남기지 않는다. 5xx는 스택 트레이스와 함께 남긴다.
 *
 * 에러 응답은 Content-Type을 JSON으로 정해 둔다. 정하지 않으면 요청의 Accept로 형식을 고르는데,
 * Accept가 JSON을 받지 않으면(예: `application/xml`) 에러 body를 쓰지 못해 빈 406이 나간다.
 */
@RestControllerAdvice
class GlobalExceptionHandler : ResponseEntityExceptionHandler() {

    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(DomainException::class)
    fun handleDomainException(e: DomainException): ResponseEntity<ApiErrorResponse> {
        val body = ApiErrorResponse.of(e.errorCode)
        if (body.status >= 500) {
            log.error("[{}] {}", body.code, e.message, e)
        } else {
            // DomainException의 메시지는 개발자가 쓴 디버깅용 문장이라 로그에 남긴다
            log.warn("[{}] {}", body.code, e.message)
        }
        return errorResponse(body)
    }

    @ExceptionHandler(Exception::class)
    fun handleUnexpected(e: Exception): ResponseEntity<ApiErrorResponse> {
        log.error("[{}] 처리하지 못한 예외", CommonErrorCode.INTERNAL_ERROR.code, e)
        val body = ApiErrorResponse.of(CommonErrorCode.INTERNAL_ERROR)
        return errorResponse(body)
    }

    /** Spring MVC 예외는 모두 여기를 거친다. status와 헤더(예: 405의 Allow)는 Spring이 정한 대로 둔다. */
    override fun handleExceptionInternal(
        ex: Exception,
        body: Any?,
        headers: HttpHeaders,
        statusCode: HttpStatusCode,
        request: WebRequest,
    ): ResponseEntity<Any>? {
        if (request is ServletWebRequest && request.response?.isCommitted == true) {
            return null
        }
        val status = statusCode.value()
        val errorCode = ErrorTypeStatus.commonCodeOf(status)
        val errors = if (errorCode == CommonErrorCode.INVALID_INPUT) fieldErrorsOf(ex) else emptyList()
        when {
            ex is NoResourceFoundException -> Unit
            status >= 500 -> log.error("[{}] {}", errorCode.code, ex.javaClass.simpleName, ex)
            else -> log.warn("[{}] {} fields={}", errorCode.code, ex.javaClass.simpleName, errors.map { it.field })
        }
        return ResponseEntity.status(statusCode)
            .headers(headers)
            .contentType(MediaType.APPLICATION_JSON)
            .body(ApiErrorResponse.of(errorCode, status, errors))
    }

    private fun errorResponse(body: ApiErrorResponse): ResponseEntity<ApiErrorResponse> =
        ResponseEntity.status(body.status).contentType(MediaType.APPLICATION_JSON).body(body)

    private fun fieldErrorsOf(ex: Exception): List<FieldErrorResponse> = when (ex) {
        is MethodArgumentNotValidException ->
            ex.bindingResult.fieldErrors.map { it.toResponse() } +
                ex.bindingResult.globalErrors.map { FieldErrorResponse(it.objectName, it.defaultMessage ?: INVALID) }

        is HandlerMethodValidationException -> ex.parameterValidationResults.flatMap { result ->
            if (result is ParameterErrors) {
                result.fieldErrors.map { it.toResponse() }
            } else {
                val name = requestNameOf(result.methodParameter)
                result.resolvableErrors.map { FieldErrorResponse(name, it.defaultMessage ?: INVALID) }
            }
        }

        is HttpMessageNotReadableException -> listOfNotNull(jsonFieldErrorOf(ex))
        is TypeMismatchException -> listOfNotNull(ex.propertyName?.let { FieldErrorResponse(it, INVALID_FORMAT) })
        is MissingServletRequestParameterException -> listOf(FieldErrorResponse(ex.parameterName, REQUIRED))
        else -> emptyList()
    }

    /** JSON을 객체로 바꾸다 실패한 필드. JSON 문법 오류처럼 필드를 알 수 없으면 null */
    private fun jsonFieldErrorOf(ex: HttpMessageNotReadableException): FieldErrorResponse? {
        val cause = generateSequence(ex.cause) { it.cause }.filterIsInstance<DatabindException>().firstOrNull()
            ?: return null
        val path = cause.path.fold("") { acc, ref ->
            when {
                ref.propertyName != null -> if (acc.isEmpty()) ref.propertyName else "$acc.${ref.propertyName}"
                ref.index >= 0 -> "$acc[${ref.index}]"
                else -> acc
            }
        }
        if (path.isEmpty()) return null
        val reason = if (cause is KotlinInvalidNullException) REQUIRED else INVALID_FORMAT
        return FieldErrorResponse(path, reason)
    }

    /**
     * 요청에 쓰는 이름. `@RequestParam("page") count`면 `page`다.
     * 어노테이션에 이름이 없으면 메서드 인자 이름을 쓴다.
     */
    private fun requestNameOf(parameter: MethodParameter): String {
        val declared = parameter.getParameterAnnotation(RequestParam::class.java)?.let { it.name.ifEmpty { it.value } }
            ?: parameter.getParameterAnnotation(PathVariable::class.java)?.let { it.name.ifEmpty { it.value } }
            ?: parameter.getParameterAnnotation(RequestHeader::class.java)?.let { it.name.ifEmpty { it.value } }
        return declared?.takeIf { it.isNotEmpty() } ?: parameter.parameterName ?: "unknown"
    }

    /**
     * 값 변환 실패(바인딩 실패)의 Spring 메시지에는 요청 값과 Java 타입 이름이 들어 있다.
     * 그래서 고정 문구로 바꾸고, 일반 검증 실패는 제약 어노테이션의 메시지를 쓴다.
     */
    private fun FieldError.toResponse() =
        FieldErrorResponse(field, if (isBindingFailure) INVALID_FORMAT else defaultMessage ?: INVALID)

    private companion object {
        const val REQUIRED = "필수 값입니다."
        const val INVALID_FORMAT = "형식이 올바르지 않습니다."
        const val INVALID = "올바르지 않은 값입니다."
    }
}
