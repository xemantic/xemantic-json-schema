/*
 * Copyright 2026 Kazimierz Pogoda / Xemantic
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.xemantic.json.schema.buildlogic

import com.vanniktech.maven.publish.MavenPublishPlugin
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation
import org.jetbrains.kotlin.gradle.targets.jvm.KotlinJvmTarget
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest
import org.jetbrains.kotlin.powerassert.gradle.PowerAssertGradleExtension
import org.jetbrains.kotlin.powerassert.gradle.PowerAssertGradlePlugin

/**
 * What every published module of this build shares: the compiler options, ABI validation,
 * power-assert, Dokka and the Maven publication.
 *
 * Apply it after `kotlin.multiplatform` in the `plugins { }` block of a module.
 * The targets are declared by the module itself, usually with [allTargets].
 */
@Suppress("unused") // used by gradle
class JsonSchemaConventionPlugin : Plugin<Project> {

    @OptIn(ExperimentalKotlinGradlePluginApi::class, ExperimentalAbiValidation::class)
    override fun apply(target: Project): Unit = with(target) {

        val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
        val javaTarget = libs.findVersion("javaTarget").get().toString()
        val kotlinTarget = KotlinVersion.fromVersion(libs.findVersion("kotlinTarget").get().toString())

        plugins.apply(PowerAssertGradlePlugin::class.java)
        extensions.configure<PowerAssertGradleExtension> {
            functions.set(
                listOf(
                    "kotlin.assert",
                    "com.xemantic.kotlin.test.assert",
                    "com.xemantic.kotlin.test.have"
                )
            )
        }

        plugins.apply("org.jetbrains.dokka")
        plugins.apply(MavenPublishPlugin::class.java)

        extensions.configure<KotlinMultiplatformExtension> {

            explicitApi()

            abiValidation()

            compilerOptions {
                apiVersion.set(kotlinTarget)
                languageVersion.set(kotlinTarget)
                extraWarnings.set(true)
                progressiveMode.set(true)
                freeCompilerArgs.add("-Xcontext-sensitive-resolution")
            }

            // set up according to https://jakewharton.com/gradle-toolchains-are-rarely-a-good-idea/
            targets.withType(KotlinJvmTarget::class.java).configureEach {
                compilerOptions {
                    jvmTarget.set(JvmTarget.fromTarget(javaTarget))
                    freeCompilerArgs.add("-Xjdk-release=$javaTarget")
                }
            }

        }

        // Skips the tests which require XCode components to be installed.
        // The Kotlin Gradle plugin enables these tasks in its own afterEvaluate,
        // so they have to be disabled from an afterEvaluate registered after it.
        afterEvaluate {
            tasks.withType<KotlinNativeSimulatorTest>().matching {
                it.name == "tvosSimulatorArm64Test" || it.name == "watchosSimulatorArm64Test"
            }.configureEach { enabled = false }
        }

    }

}

/**
 * Declares every target a module of this build is published for.
 */
@OptIn(ExperimentalWasmDsl::class)
fun KotlinMultiplatformExtension.allTargets() {

    jvm()

    js {
        browser()
        nodejs()
        binaries.library()
    }

    wasmJs {
        browser()
        nodejs()
        d8()
        binaries.library()
    }

    wasmWasi {
        wasmtime()
        binaries.library()
    }

    // native, see https://kotlinlang.org/docs/native-target-support.html
    // tier 1
    macosArm64()
    iosSimulatorArm64()
    iosArm64()

    // tier 2
    linuxX64()
    linuxArm64()
    watchosSimulatorArm64()
    watchosArm64()
    tvosSimulatorArm64()
    tvosArm64()

    // tier 3
    mingwX64()
    watchosDeviceArm64()
    iosX64()

}
