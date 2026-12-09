import com.xemantic.json.schema.buildlogic.allTargets

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.plugin.serialization)
    id("xemantic.json.schema.convention")
}

description = "JSON Schema annotations of @Serializable Kotlin classes, independent of the tools reading them"

kotlin {

    allTargets()

    sourceSets {

        commonMain {
            dependencies {
                api(libs.kotlinx.serialization.core)
            }
        }

        commonTest {
            dependencies {
                // only FormatTest needs the model, to keep the Format constants in sync with StringFormat
                implementation(project(":xemantic-json-schema-core"))
                implementation(libs.kotlin.test)
                implementation(libs.xemantic.kotlin.test)
            }
        }

    }

}
