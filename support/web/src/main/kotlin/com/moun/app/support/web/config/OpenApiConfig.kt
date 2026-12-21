package com.moun.app.support.web.config

import com.moun.app.support.web.error.ApiErrorResponse
import io.swagger.v3.core.converter.ModelConverters
import io.swagger.v3.oas.models.Components
import io.swagger.v3.oas.models.media.Schema
import io.swagger.v3.oas.models.security.SecurityRequirement
import io.swagger.v3.oas.models.security.SecurityScheme
import org.springdoc.core.customizers.OpenApiCustomizer

/**
 * Swagger 공통 설정.
 *
 * - `ApiErrorResponse` 스키마를 등록하고 모든 4xx, 5xx 응답 body를 이 스키마로 채운다.
 *   API마다 가능한 에러 코드는 Controller가 구현하는 `XxxApiDocs` 인터페이스의 `@ApiResponse`에 content 없이 적는다
 * - Bearer 토큰 보안 스키마를 등록해 Swagger UI에서 토큰을 넣고 호출할 수 있게 한다
 *
 * 문서를 끄는 것은 `springdoc.api-docs.enabled`, `springdoc.swagger-ui.enabled`로 한다.
 */
object OpenApiConfig {

    const val BEARER_SCHEME = "bearerAuth"

    fun customizer() = OpenApiCustomizer { openApi ->
        val components = openApi.components ?: Components().also { openApi.components = it }
        // read는 최상위 모델만 돌려준다. errors가 가리키는 FieldErrorResponse까지 등록하려면 readAll을 쓴다
        ModelConverters.getInstance().readAll(ApiErrorResponse::class.java).forEach { (name, schema) ->
            components.addSchemas(name, schema)
        }
        components.addSecuritySchemes(
            BEARER_SCHEME,
            SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT"),
        )
        openApi.addSecurityItem(SecurityRequirement().addList(BEARER_SCHEME))

        // content 없이 적은 응답에는 springdoc이 메서드 반환 타입을 채우므로 에러 응답은 여기서 덮어쓴다
        val errorSchema = Schema<Any>().`$ref`("#/components/schemas/ApiErrorResponse")
        openApi.paths.orEmpty().values
            .flatMap { it.readOperations() }
            .flatMap { operation -> operation.responses.orEmpty().filterKeys { it.startsWith('4') || it.startsWith('5') }.values }
            .forEach { response -> response.content.orEmpty().values.forEach { it.schema = errorSchema } }
    }
}
