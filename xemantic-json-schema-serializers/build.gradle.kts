import com.xemantic.json.schema.buildlogic.allTargets

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.plugin.serialization)
    id("xemantic.json.schema.convention")
}

description = "Serializers of common types, which describe them with JSON Schema annotations, independent of the tools reading them"

kotlin {

    // JVM only, as long as every serializer is of a JVM type:
    // a target without sources produces no klib, which fails its publication
    jvm()

    sourceSets {

        commonMain {
            dependencies {
                api(project(":xemantic-json-schema-annotations"))
            }
        }

        commonTest {
            dependencies {
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.kotlin.test)
                implementation(libs.xemantic.kotlin.test)
            }
        }

    }

}
