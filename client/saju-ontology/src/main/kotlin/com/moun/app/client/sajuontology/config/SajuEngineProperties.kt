package com.moun.app.client.sajuontology.config

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/**
 * 사주 엔진 클라이언트 설정. 값은 모듈의 `saju-engine.yml`과 환경 변수로 준다.
 *
 * @property mode 구현을 고른다. 운영 프로필에서는 `stub`이면 앱이 뜨지 않는다
 * @property baseUrl 엔진 주소. `http`인데 비어 있으면 앱이 뜨지 않는다
 * @property readTimeout 오늘 호출의 연결과 읽기 한도
 * @property reportTimeout 결과 리포트 호출의 연결과 읽기 한도. 오늘과 따로 만든 RestClient에 건다
 * @property retryCount 503, 시간 초과, 연결 실패 뒤에 다시 부르는 횟수
 * @property serviceStandard 켜면 두 질문 유형에 `options.service_standard`를 싣는다
 * @property maxConcurrent 동시에 보내는 요청 수. 엔진은 대기열 상한이 없어 서버가 막는다
 * @property retryBackoff 다시 부르기 전에 쉬는 시간
 */
@ConfigurationProperties("saju-engine")
data class SajuEngineProperties(
    val mode: Mode = Mode.STUB,
    val baseUrl: String? = null,
    val readTimeout: Duration = Duration.ofSeconds(3),
    val reportTimeout: Duration = Duration.ofSeconds(20),
    val retryCount: Int = 1,
    val serviceStandard: Boolean = false,
    val maxConcurrent: Int = 4,
    val retryBackoff: Duration = Duration.ofMillis(200),
) {
    enum class Mode { STUB, HTTP }
}
