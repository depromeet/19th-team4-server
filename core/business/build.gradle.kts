plugins {
    id("saju.kotlin-library")
}

dependencies {
    implementation(project(":core:domain"))

    testImplementation(project(":support:test-support"))
}
