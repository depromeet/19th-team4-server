package com.moun.app.support.web.config

import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.Operation
import io.swagger.v3.oas.models.PathItem
import io.swagger.v3.oas.models.Paths
import io.swagger.v3.oas.models.media.Content
import io.swagger.v3.oas.models.media.MediaType
import io.swagger.v3.oas.models.media.Schema
import io.swagger.v3.oas.models.responses.ApiResponse
import io.swagger.v3.oas.models.responses.ApiResponses
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OpenApiConfigTest {

    @Test
    fun `에러 응답 스키마와 그 안에서 참조하는 필드 오류 스키마를 함께 등록한다`() {
        val openApi = OpenAPI()

        OpenApiConfig.customizer().customise(openApi)

        val schemas = openApi.components.schemas
        assertTrue(schemas.containsKey("ApiErrorResponse"), schemas.keys.toString())
        assertTrue(schemas.containsKey("FieldErrorResponse"), schemas.keys.toString())
        assertEquals(
            "#/components/schemas/FieldErrorResponse",
            schemas.getValue("ApiErrorResponse").properties.getValue("errors").items.`$ref`,
        )
    }

    @Test
    fun `Bearer 토큰 보안 스키마를 등록한다`() {
        val openApi = OpenAPI()

        OpenApiConfig.customizer().customise(openApi)

        assertEquals("bearer", openApi.components.securitySchemes.getValue(OpenApiConfig.BEARER_SCHEME).scheme)
    }

    @Test
    fun `4xx, 5xx 응답 body는 에러 응답 스키마로 채우고 성공 응답은 그대로 둔다`() {
        fun response() = ApiResponse().content(
            Content().addMediaType("*/*", MediaType().schema(Schema<Any>().`$ref`(RETURN_TYPE))),
        )
        val operation = Operation().responses(
            ApiResponses()
                .addApiResponse("200", response())
                .addApiResponse("401", response())
                .addApiResponse("500", response()),
        )
        val openApi = OpenAPI().paths(Paths().addPathItem("/test", PathItem().post(operation)))

        OpenApiConfig.customizer().customise(openApi)

        val schemaOf = { code: String -> operation.responses.getValue(code).content.getValue("*/*").schema.`$ref` }
        assertEquals(RETURN_TYPE, schemaOf("200"))
        assertEquals("#/components/schemas/ApiErrorResponse", schemaOf("401"))
        assertEquals("#/components/schemas/ApiErrorResponse", schemaOf("500"))
    }

    private companion object {
        const val RETURN_TYPE = "#/components/schemas/ApiResultTokenResponse"
    }
}
