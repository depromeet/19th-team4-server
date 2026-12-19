// 모든 모듈의 기본 설정: Kotlin/JVM, Spring BOM, 테스트
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm")
    kotlin("plugin.spring")
    `java-library`
}

val libs = versionCatalogs.named("libs")
fun lib(alias: String) = libs.findLibrary(alias).get()

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(libs.findVersion("java").get().requiredVersion)
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.fromTarget(libs.findVersion("java").get().requiredVersion)
        freeCompilerArgs.addAll("-Xjsr305=strict", "-Xannotation-default-target=param-property")
    }
}

dependencies {
    val springBootBom = platform(lib("spring-boot-bom"))
    implementation(springBootBom)
    testImplementation(springBootBom)
    testRuntimeOnly(springBootBom)

    implementation(lib("kotlin-reflect"))

    testImplementation(lib("kotlin-test-junit5"))
    testImplementation(lib("mockk"))
    testRuntimeOnly(lib("junit-platform-launcher"))
}

// testFixtures 소스셋에도 Spring Boot BOM을 적용한다
plugins.withId("java-test-fixtures") {
    dependencies {
        "testFixturesImplementation"(platform(lib("spring-boot-bom")))
    }
}

// 실제 LLM을 부르는 테스트(@Tag("llm"))는 비용이 들어 기본 실행과 CI에서 뺀다.
// 돌릴 때: ANTHROPIC_API_KEY=... ./gradlew test -PllmTests
val includeLlmTests = providers.gradleProperty("llmTests").isPresent

// 실제 사주 엔진을 부르는 테스트(@Tag("engine"))는 엔진을 띄워야 해서 기본 실행과 CI에서 뺀다.
// 돌릴 때: SAJU_ENGINE_BASE_URL=http://localhost:8788 ./gradlew test -PengineTests
val includeEngineTests = providers.gradleProperty("engineTests").isPresent

tasks.withType<Test>().configureEach {
    useJUnitPlatform {
        if (!includeLlmTests) excludeTags("llm")
        if (!includeEngineTests) excludeTags("engine")
    }
    // API 키와 엔진 주소(환경변수)는 태스크 입력이 아니라서, 값만 넣고 다시 돌리면 이전 결과(실호출을 건너뛴 결과)를 재사용한다
    if (includeLlmTests || includeEngineTests) outputs.upToDateWhen { false }
}
