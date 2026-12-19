plugins {
    id("moun.spring-boot-app")
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:business"))
    implementation(project(":infra:ai"))
    implementation(project(":infra:storage"))
    implementation(project(":client:social-login"))
    implementation(project(":client:saju-ontology"))
    implementation(project(":support:web"))
    implementation(project(":support:logging"))
    implementation(project(":support:monitoring"))
    implementation(libs.spring.boot.starter.security.oauth2.resource.server)

    testImplementation(project(":support:test-support"))
    testImplementation(testFixtures(project(":core:domain")))
    testImplementation(testFixtures(project(":client:saju-ontology")))
    testImplementation(libs.spring.boot.starter.webmvc.test)
}
