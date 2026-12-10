plugins {
    id("moun.kotlin-library")
}

dependencies {
    implementation(platform(libs.spring.ai.bom))
    implementation(libs.spring.ai.client.chat)
    // 제공사를 바꾸면 이 starter와 설정(ai.yml)만 바꾼다. 앱은 LlmClient만 쓴다
    implementation(libs.spring.ai.starter.model.anthropic)
    // LLM 응답 JSON을 Kotlin data class로 읽는다 (Spring AI는 Jackson 3를 쓴다)
    implementation(libs.jackson.module.kotlin)

}
