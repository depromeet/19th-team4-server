plugins {
    id("moun.jpa")
    `java-test-fixtures`
}

dependencies {
    api(project(":support:error"))
    api(libs.spring.boot.starter.data.jpa)
    implementation(libs.tyme4j)
    runtimeOnly(libs.mysql.connector)
    runtimeOnly(libs.spring.boot.starter.flyway)
    runtimeOnly(libs.flyway.mysql)

    // 계산기 계약 테스트(PillarCalculatorContract)를 상속하는 쪽도 JUnit과 kotlin-test가 필요하다
    testFixturesApi(libs.kotlin.test.junit5)

    testImplementation(project(":support:test-support"))
    testImplementation(libs.spring.boot.starter.data.jpa.test)
}
