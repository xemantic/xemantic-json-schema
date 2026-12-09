import com.xemantic.json.schema.buildlogic.allTargets

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.plugin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.xemantic.kotlin.data.api)
    id("xemantic.json.schema.convention")
}

description = "Defines the tool of an LLM from an annotated @Serializable Kotlin class, and adapts its JSON Schema to what the tool use (function calling) of an LLM API accepts"

kotlin {

    allTargets()

    sourceSets {

        commonMain {
            dependencies {
                api(project(":xemantic-json-schema-generator"))
            }
        }

        commonTest {
            dependencies {
                implementation(libs.kotlin.test)
                implementation(libs.xemantic.kotlin.test)
            }
        }

    }

}
