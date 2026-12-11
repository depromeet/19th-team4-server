package com.moun.app.api.common.security

import com.moun.app.support.web.error.ApiErrorResponseWriter
import org.junit.jupiter.api.Test
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.security.access.AccessDeniedException
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals

class ApiAccessDeniedHandlerTest {
    @Test
    fun `권한이 없으면 403 FORBIDDEN으로 응답한다`() {
        val jsonMapper = JsonMapper.builder().build()
        val response = MockHttpServletResponse()

        ApiAccessDeniedHandler(ApiErrorResponseWriter(jsonMapper)).handle(MockHttpServletRequest(), response, AccessDeniedException("denied"))

        assertEquals(403, response.status)
        assertEquals("FORBIDDEN", jsonMapper.readTree(response.contentAsString)["code"].asString())
    }
}
