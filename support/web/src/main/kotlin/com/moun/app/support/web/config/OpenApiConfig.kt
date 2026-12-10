package com.moun.app.support.web.config

import com.moun.app.support.web.error.ApiErrorResponse
import io.swagger.v3.core.converter.ModelConverters
import io.swagger.v3.oas.models.Components
import io.swagger.v3.oas.models.security.SecurityRequirement
import io.swagger.v3.oas.models.security.SecurityScheme
import org.springdoc.core.customizers.OpenApiCustomizer

/**
 * Swagger 공통 설정.
 *
 * - `ApiErrorResponse` 스키마를 등록한다. API마다 가능한 에러 코드는 Controller의 Swagger `@ApiResponse`에 적는다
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
    }
}
