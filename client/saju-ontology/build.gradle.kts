plugins {
    id("moun.kotlin-library")
    `java-test-fixtures`
}

dependencies {
    implementation(project(":support:http-client"))
    // 엔진 응답은 모듈 안에서만 JSON 트리로 읽고, 밖으로는 모듈이 정한 값 타입만 낸다
    implementation(libs.jackson.module.kotlin)

    testImplementation(libs.spring.boot.starter.test)
    testFixturesImplementation(libs.jackson.module.kotlin)
}
