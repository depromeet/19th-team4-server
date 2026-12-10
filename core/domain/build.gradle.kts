plugins {
    id("moun.jpa")
    `java-test-fixtures`
}

dependencies {
    api(project(":support:error"))
    api(libs.spring.boot.starter.data.jpa)
    runtimeOnly(libs.mysql.connector)
    runtimeOnly(libs.spring.boot.starter.flyway)
    runtimeOnly(libs.flyway.mysql)

    testImplementation(project(":support:test-support"))
    testImplementation(libs.spring.boot.starter.data.jpa.test)
}
