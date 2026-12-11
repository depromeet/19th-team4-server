plugins {
    id("moun.kotlin-library")
}

dependencies {
    implementation(project(":support:http-client"))
    implementation(libs.spring.boot.starter.validation)

    testImplementation(libs.spring.boot.starter.test)
}
