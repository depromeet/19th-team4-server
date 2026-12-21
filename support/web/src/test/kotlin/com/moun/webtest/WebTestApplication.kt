package com.moun.webtest

import com.moun.app.support.error.DomainException
import com.moun.app.support.error.ErrorCode
import com.moun.app.support.error.ErrorType
import com.moun.app.support.web.error.ApiErrorResponseWriter
import com.moun.app.support.web.response.ApiResult
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse
import jakarta.servlet.Filter
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.context.annotation.Bean
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime

/**
 * support:web 테스트용 앱. 이 패키지만 스캔하므로 support:web의 Bean은 자동 설정으로만 등록된다.
 */
@SpringBootApplication
class WebTestApplication {

    /** 필터에서 난 실패가 같은 형식으로 나가는지 확인하는 필터 */
    @Bean
    fun testFilter(writer: ApiErrorResponseWriter) = Filter { request, response, chain ->
        when ((request as HttpServletRequest).requestURI) {
            "/filter/writer" -> writer.write(response as HttpServletResponse, TestErrorCode.TEST_UNAUTHENTICATED)
            "/filter/domain" -> throw DomainException(TestErrorCode.TEST_UNAUTHENTICATED, "필터 디버깅 메시지")
            "/filter/boom" -> throw IllegalStateException("필터 내부 정보")
            else -> chain.doFilter(request, response)
        }
    }
}

enum class TestErrorCode(
    override val message: String,
    override val type: ErrorType,
) : ErrorCode {
    TEST_INVALID("테스트 입력 오류", ErrorType.INVALID_INPUT),
    TEST_UNAUTHENTICATED("테스트 인증 필요", ErrorType.UNAUTHENTICATED),
    TEST_FORBIDDEN("테스트 권한 없음", ErrorType.FORBIDDEN),
    TEST_NOT_FOUND("테스트 대상 없음", ErrorType.NOT_FOUND),
    TEST_CONFLICT("테스트 충돌", ErrorType.CONFLICT),
    TEST_INTERNAL("테스트 내부 오류", ErrorType.INTERNAL),
    TEST_UNAVAILABLE("테스트 잠시 응답 불가", ErrorType.UNAVAILABLE),
    ;

    override val code: String get() = name
}

enum class Kind { FOUNDATION }

data class SampleResponse(
    val date: LocalDate,
    val time: LocalTime,
    val instant: Instant,
    val offsetDateTime: OffsetDateTime,
    val kind: Kind,
    val nothing: String?,
)

data class ProfileRequest(
    @field:NotBlank(message = "생년월일을 입력해 주세요.")
    val birthDate: String,
)

data class SearchQuery(
    @field:Positive(message = "양수여야 합니다.")
    var count: Int = 1,
)

data class CreateRequest(
    @field:Size(min = 1, max = 10, message = "1~10자로 입력해 주세요.")
    val name: String,
    @field:Valid
    val profile: ProfileRequest,
    val time: LocalTime? = null,
)

@RestController
@RequestMapping("/test")
class TestController {

    @GetMapping("/ok")
    fun ok() = ApiResult.ok(
        SampleResponse(
            date = LocalDate.of(2026, 12, 10),
            time = LocalTime.of(9, 0, 30),
            instant = Instant.parse("2026-12-10T00:00:00Z"),
            offsetDateTime = OffsetDateTime.parse("2026-12-10T00:00:00Z"),
            kind = Kind.FOUNDATION,
            nothing = null,
        ),
    )

    @PostMapping("/created")
    fun created(@Valid @RequestBody request: CreateRequest) = ApiResult.created(request)

    @DeleteMapping("/empty")
    fun empty() = ApiResult.ok()

    @GetMapping("/domain/{code}")
    fun domain(@PathVariable code: TestErrorCode): Nothing = throw DomainException(code, "memberId=3 디버깅 메시지")

    @GetMapping("/param")
    fun param(@RequestParam count: Int) = ApiResult.ok(count)

    @GetMapping("/path/{id}")
    fun path(@PathVariable @Positive(message = "양수여야 합니다.") id: Long) = ApiResult.ok(id)

    @GetMapping("/alias")
    fun alias(@RequestParam("page") @Positive(message = "양수여야 합니다.") count: Int) = ApiResult.ok(count)

    @GetMapping("/model")
    fun model(@Valid @ModelAttribute query: SearchQuery) = ApiResult.ok(query.count)

    @GetMapping("/boom")
    fun boom(): Nothing = throw IllegalStateException("SELECT * FROM member 내부 정보")

    @GetMapping("/require")
    fun require(): ApiResult<Unit> {
        require(false) { "호출하는 쪽이 지켰어야 할 전제" }
        return ApiResult.ok()
    }
}

interface DocsTestApiDocs {
    @Operation(summary = "문서 인터페이스 테스트")
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "400", description = "INVALID_INPUT: id가 양수가 아님")
    fun docs(id: Long): ApiResult<Long>
}

@RestController
class DocsTestController : DocsTestApiDocs {
    @GetMapping("/test/docs/{id}")
    override fun docs(@PathVariable @Positive(message = "양수여야 합니다.") id: Long) = ApiResult.ok(id)
}
