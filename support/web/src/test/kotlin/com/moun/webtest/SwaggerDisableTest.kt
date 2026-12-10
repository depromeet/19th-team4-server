package com.moun.webtest

import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlin.test.assertEquals

/**
 * `web.yml`을 import하는 앱이 자기 설정 파일에서 Swagger를 끌 수 있는지 확인한다.
 * import한 파일의 값은 앱 설정보다 우선하므로, `web.yml`이 springdoc 값을 정하면 이 테스트가 실패한다.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = ["spring.config.name=swagger-off"],
)
class SwaggerDisableTest {

    @LocalServerPort
    private var port: Int = 0

    @Test
    fun `앱 설정에서 springdoc api-docs enabled를 false로 하면 API 문서가 열리지 않는다`() {
        val request = HttpRequest.newBuilder(URI.create("http://localhost:$port/v3/api-docs")).build()
        val response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString())

        assertEquals(404, response.statusCode())
    }
}
