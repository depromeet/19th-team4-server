package com.moun.app.support.web.config

import com.moun.app.support.web.error.ApiErrorController
import com.moun.app.support.web.error.ApiErrorResponseWriter
import com.moun.app.support.web.error.GlobalExceptionHandler
import com.moun.app.support.web.response.ApiResultStatusAdvice
import org.hibernate.validator.HibernateValidatorConfiguration
import org.springdoc.core.customizers.OpenApiCustomizer
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer
import org.springframework.boot.validation.autoconfigure.ValidationConfigurationCustomizer
import org.springframework.boot.webmvc.autoconfigure.error.ErrorMvcAutoConfiguration
import org.springframework.boot.webmvc.error.ErrorController
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import tools.jackson.databind.json.JsonMapper

/**
 * 앱이 `support:web`에 의존하면 공통 응답, 예외 처리, JSON 형식, 검증, Swagger 설정을 등록한다.
 * `BasicErrorController` 대신 [ApiErrorController]가 등록되도록 `ErrorMvcAutoConfiguration`보다 먼저 처리한다.
 *
 * [GlobalExceptionHandler], [ApiResultStatusAdvice], [ApiErrorController]는 Spring MVC가 인식하려면
 * `@RestControllerAdvice`, `@RestController`가 있어야 해서, `com.moun.app`을 스캔하는 앱에서는 스캔으로 먼저 등록된다.
 * - 그런 앱에서 아래 `@ConditionalOnMissingBean`은 같은 Bean이 두 번 등록되지 않게 막기만 한다.
 *   클래스 단위의 `@ConditionalOnWebApplication`도 이 세 Bean에는 적용되지 않는다.
 * - 그래서 그런 앱은 이 세 Bean을 자기 Bean으로 바꿔 쓸 수 없다. 자기 `ErrorController`를 등록하면 `/error` 매핑이 겹친다.
 * - `com.moun.app.support`를 스캔하지 않는 앱(이 모듈의 테스트 앱 등)에서는 여기서 등록된다.
 *
 * 나머지([ApiErrorResponseWriter], Jackson, 검증, Swagger 설정)는 어노테이션이 없어 여기서만 등록된다.
 */
@AutoConfiguration(before = [ErrorMvcAutoConfiguration::class])
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
class WebAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    fun globalExceptionHandler() = GlobalExceptionHandler()

    @Bean
    @ConditionalOnMissingBean
    fun apiResultStatusAdvice() = ApiResultStatusAdvice()

    @Bean
    @ConditionalOnMissingBean(ErrorController::class)
    fun apiErrorController() = ApiErrorController()

    @Bean
    @ConditionalOnMissingBean
    fun apiErrorResponseWriter(jsonMapper: JsonMapper) = ApiErrorResponseWriter(jsonMapper)

    // `XxxApiDocs`를 구현한 Controller가 파라미터에 제약을 달면 Hibernate Validator가 모든 요청을 500(HV000151)으로 막아서 이 검사를 끈다
    @Bean
    fun mounValidationConfigurationCustomizer() = ValidationConfigurationCustomizer { configuration ->
        configuration.addProperty(HibernateValidatorConfiguration.ALLOW_PARAMETER_CONSTRAINT_OVERRIDE, "true")
    }

    @Bean
    fun mounJsonMapperCustomizer(): JsonMapperBuilderCustomizer = JacksonConfig.customizer()

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(OpenApiCustomizer::class)
    class OpenApi {
        @Bean
        fun mounOpenApiCustomizer(): OpenApiCustomizer = OpenApiConfig.customizer()
    }
}
