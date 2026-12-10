package com.moun.app.support.web.error

import com.moun.app.support.error.DomainException
import jakarta.servlet.RequestDispatcher
import jakarta.servlet.http.HttpServletRequest
import org.slf4j.LoggerFactory
import org.springframework.boot.webmvc.error.ErrorController
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * Controller 밖에서 난 실패를 [ApiErrorResponse]로 바꾼다.
 *
 * 필터에서 예외가 올라오거나 서블릿 컨테이너가 에러 status를 정하면 `/error`로 넘어온다.
 * 이 Bean이 있으면 Spring Boot의 `BasicErrorController`는 등록되지 않는다.
 */
@RestController
class ApiErrorController : ErrorController {

    private val log = LoggerFactory.getLogger(javaClass)

    @RequestMapping("\${server.error.path:\${error.path:/error}}")
    fun error(request: HttpServletRequest): ResponseEntity<ApiErrorResponse> {
        val exception = request.getAttribute(RequestDispatcher.ERROR_EXCEPTION) as? Throwable
        val domainException = generateSequence(exception) { it.cause }.filterIsInstance<DomainException>().firstOrNull()
        val body = if (domainException != null) {
            ApiErrorResponse.of(domainException.errorCode)
        } else {
            val status = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE) as? Int ?: 500
            ApiErrorResponse.of(ErrorTypeStatus.commonCodeOf(status), status)
        }
        when {
            body.status >= 500 -> log.error("[{}] Controller 밖에서 난 예외", body.code, exception)
            domainException != null -> log.warn("[{}] {}", body.code, domainException.message)
        }
        // Accept와 상관없이 JSON으로 쓴다(GlobalExceptionHandler와 같은 이유)
        return ResponseEntity.status(body.status).contentType(MediaType.APPLICATION_JSON).body(body)
    }
}
