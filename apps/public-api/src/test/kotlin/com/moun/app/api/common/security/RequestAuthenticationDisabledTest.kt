package com.moun.app.api.common.security

import com.moun.app.api.auth.service.AccessTokenIssuer
import com.moun.apitest.security.AuthMemberTestController
import com.moun.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.context.annotation.Import
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ImportTestcontainers(MySqlTestContainer::class)
@Import(AuthMemberTestController::class)
class RequestAuthenticationDisabledTest {
    @LocalServerPort
    private var port: Int = 0

    @Autowired
    private lateinit var jsonMapper: JsonMapper

    @Autowired
    private lateinit var accessTokenIssuer: AccessTokenIssuer

    private val api by lazy { SecurityTestApi(port, jsonMapper) }

    @Test
    fun `요청 인증이 꺼져 있으면 토큰 없이도 통과하고 AuthMember는 null이다`() {
        val result = api.get(AuthMemberTestController.PATH)

        assertEquals(200, result.status, result.raw)
        assertTrue(result.body["data"].isNull, result.raw)
    }

    @Test
    fun `요청 인증이 꺼져 있어도 보낸 토큰은 검증한다`() {
        api.get(AuthMemberTestController.PATH, "Bearer not-a-jwt").assertError(401, "INVALID_ACCESS_TOKEN")

        val result = api.get(AuthMemberTestController.PATH, "Bearer ${accessTokenIssuer.issue(7)}")
        assertEquals(7, result.body["data"].asLong(), result.raw)
    }
}
