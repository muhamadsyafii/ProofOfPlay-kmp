plugins {
    `kotlin-dsl`
    `java-gradle-plugin`
}

repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    compileOnly("com.android.tools.build:gradle:${libs.versions.agp.get()}")
    compileOnly("org.jetbrains.kotlin:kotlin-gradle-plugin:${libs.versions.kotlin.get()}")
    compileOnly("androidx.room3:room3-gradle-plugin:${libs.versions.room.get()}")
    implementation("com.vanniktech:gradle-maven-publish-plugin:0.37.0")
}

gradlePlugin {
    plugins {
        register("proofOfPlayLibrary") {
            id = "com.apex.proofofplay.library"
            implementationClass = "com.apex.proofofplay.buildlogic.ProofOfPlayLibraryConventionPlugin"
        }
    }
}
