/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.buildlogic

import androidx.room3.gradle.RoomExtension
import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryExtension
import com.vanniktech.maven.publish.MavenPublishBaseExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.ExtensionAware
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

/** Shared build rules for the headless Android/JVM POP library. */
class ProofOfPlayLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.multiplatform")
            pluginManager.apply("com.android.kotlin.multiplatform.library")
            pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")
            pluginManager.apply("com.google.devtools.ksp")
            pluginManager.apply("androidx.room3")
            pluginManager.apply("com.vanniktech.maven.publish")

            group = providers.gradleProperty("popGroup").orElse("com.apex.proofofplay").get()
            version = providers.gradleProperty("popVersion").orElse("0.1.0-SNAPSHOT").get()

            val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
            val kotlinExtension = extensions.getByType<KotlinMultiplatformExtension>()
            kotlinExtension.jvm()
            tasks.withType(KotlinJvmCompile::class.java).configureEach {
                compilerOptions.jvmTarget.set(JvmTarget.JVM_11)
                compilerOptions.freeCompilerArgs.add("-Xexpect-actual-classes")
            }
            val androidExtension = (kotlinExtension as ExtensionAware)
                .extensions.getByType<KotlinMultiplatformAndroidLibraryExtension>()
            androidExtension.apply {
                namespace = "com.apex.proofofplay"
                compileSdk = libs.findVersion("android-compileSdk").get().requiredVersion.toInt()
                minSdk = libs.findVersion("android-minSdk").get().requiredVersion.toInt()
            }

            fun dependency(configuration: String, alias: String) {
                dependencies.add(configuration, libs.findLibrary(alias).get())
            }
            listOf(
                "kotlinx-coroutines-core",
                "ktor-client-core",
                "ktor-client-content-negotiation",
                "ktor-serialization-json",
                "kotlinx-serialization-json",
                "room-runtime",
                "sqlite-bundled"
            ).forEach { dependency("commonMainImplementation", it) }
            listOf(
                "ktor-client-okhttp",
                "kotlinx-coroutines-android",
                "androidx-work-runtime-ktx"
            ).forEach { dependency("androidMainImplementation", it) }
            dependency("androidMainApi", "okhttp")
            dependency("jvmMainImplementation", "ktor-client-cio")
            dependency("commonTestImplementation", "kotlin-test")
            dependency("jvmTestImplementation", "kotlinx-coroutines-test")
            dependency("jvmTestImplementation", "ktor-client-mock")
            dependency("kspAndroid", "room-compiler")
            dependency("kspJvm", "room-compiler")

            extensions.configure<RoomExtension> {
                schemaDirectory(layout.projectDirectory.dir("schemas"))
            }
            extensions.configure<MavenPublishBaseExtension> {
                publishToMavenCentral()
                if (
                    providers.gradleProperty("signingInMemoryKey").isPresent ||
                    providers.gradleProperty("signing.secretKeyRingFile").isPresent
                ) {
                    signAllPublications()
                }
                pom {
                    name.set("Proof of Play KMP")
                    description.set("Headless Proof of Play library for Android and desktop JVM")
                    url.set("https://github.com/muhamadsyafii/ProofOfPlay-kmp")
                    licenses {
                        license {
                            name.set("MIT License")
                            url.set("https://opensource.org/licenses/MIT")
                            distribution.set("repo")
                        }
                    }
                    developers {
                        developer {
                            id.set("muhamadsyafii")
                            name.set("Muhamad Syafii")
                            email.set("muhamadsyafii4@gmail.com")
                        }
                    }
                    scm {
                        url.set("https://github.com/muhamadsyafii/ProofOfPlay-kmp")
                        connection.set("scm:git:https://github.com/muhamadsyafii/ProofOfPlay-kmp.git")
                        developerConnection.set("scm:git:ssh://git@github.com/muhamadsyafii/ProofOfPlay-kmp.git")
                    }
                }
            }
        }
    }
}
