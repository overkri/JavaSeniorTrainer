plugins {
    java
}

dependencies {
    implementation(libs.slf4j.api)

    testImplementation(libs.logback.classic)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.assertj.core)
    testImplementation(libs.awaitility)
}
