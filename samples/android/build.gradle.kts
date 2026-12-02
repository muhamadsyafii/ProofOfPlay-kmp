import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
}

kotlin {
    compilerOptions.jvmTarget = JvmTarget.JVM_11
}

android {
    namespace = "com.apex.proofofplay.sample.android"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.apex.proofofplay.sample.android"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation("io.github.muhamadsyafii:proof-of-play:0.1.0")
    implementation(libs.kotlinx.coroutines.android)
    debugImplementation(libs.chucker)
    releaseImplementation(libs.chucker.noop)
}
