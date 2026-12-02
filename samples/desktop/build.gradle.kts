plugins {
    alias(libs.plugins.kotlinJvm)
    application
}

dependencies {
    implementation("io.github.muhamadsyafii:proof-of-play:0.1.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
    runtimeOnly(libs.slf4j.nop)
}

kotlin {
    jvmToolchain(17)
}

application {
    mainClass = "com.apex.proofofplay.sample.MainKt"
}
