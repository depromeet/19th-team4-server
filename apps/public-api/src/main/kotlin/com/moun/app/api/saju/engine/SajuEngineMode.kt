package com.moun.app.api.saju.engine

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * 새 분석과 새 운세를 어느 경로로 만들지. 기본은 사주 엔진(`ontology`)이다.
 *
 * 분석과 운세에 함께 걸린다. 엔진 생산자 빈은 llm에서도 뜬다. 엔진 분석만 있는 회원의 운세는 llm에서도 엔진으로 만들어야 하고,
 * 만들 때 엔진을 부르지 않아 엔진이 없어도 앱이 뜬다.
 * 되돌릴 때는 설정만 `llm`으로 바꾼다. 이미 저장된 결과는 형식대로 남고 형식대로 응답한다.
 *
 * 접두사를 `saju.engine`으로 두면 Spring이 환경 변수 SAJU_ENGINE_MODE(엔진 클라이언트의 stub, http)를
 * 이 칸에도 이어 붙여 앱이 뜨지 않는다. 그래서 엔진 클라이언트 설정과 겹치지 않는 이름을 쓴다.
 *
 * @property mode `ontology`(사주 엔진) 또는 `llm`(이전 경로)
 * @property shadow `llm`일 때 엔진도 불러 비교한다. 아직 비교 실행이 없어 읽기만 한다
 */
@ConfigurationProperties(SajuEngineMode.PREFIX)
class SajuEngineMode(
    val mode: Mode = Mode.ONTOLOGY,
    val shadow: Boolean = false,
) {
    enum class Mode {
        LLM,
        ONTOLOGY,
    }

    companion object {
        const val PREFIX = "saju.generation"
        const val ONTOLOGY = "ontology"
    }
}
