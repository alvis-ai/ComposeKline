plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(11)
}

dependencies {
    api(project(":kline-core"))
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.junit)
}
