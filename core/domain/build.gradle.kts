plugins {
    id("saju.jpa")
    `java-test-fixtures`
}

dependencies {
    api(project(":support:error"))
    api(libs.spring.boot.starter.data.jpa)
    runtimeOnly(libs.mysql.connector)

    testImplementation(project(":support:test-support"))
    testImplementation(libs.spring.boot.starter.data.jpa.test)
}
