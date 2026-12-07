// 테스트에서만 쓴다. 각 모듈은 testImplementation으로 의존한다.
// 비즈니스를 모르는 기술 공통 코드다. 컨텍스트 이름 같은 프로젝트 지식은 인자로 받는다.
plugins {
    id("saju.kotlin-library")
}

dependencies {
    api(libs.spring.boot.starter.test)
    api(libs.spring.boot.testcontainers)
    api(libs.testcontainers.junit.jupiter)
    api(libs.testcontainers.mysql)
    api(libs.archunit.junit5)

    // 테스트 DB 스키마를 core:domain의 db/migration 스크립트로 만든다. 운영에서는 쓰지 않는다.
    runtimeOnly(libs.spring.boot.starter.flyway)
    runtimeOnly(libs.flyway.mysql)

    // 이 모듈 자체의 테스트용. 규칙 검증용 fixture 클래스가 Spring, JPA 어노테이션을 쓴다.
    testImplementation(libs.spring.boot.starter.data.jpa)
    testImplementation(libs.spring.boot.starter.webmvc)
    testImplementation(libs.mysql.connector)
}
