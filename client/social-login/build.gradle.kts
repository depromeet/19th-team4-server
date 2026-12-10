plugins {
    id("moun.kotlin-library")
}

dependencies {
    implementation(project(":support:http-client"))
    implementation(libs.spring.boot.starter.validation)
    implementation(libs.spring.security.oauth2.jose)

    testImplementation(libs.spring.boot.starter.test)
}
