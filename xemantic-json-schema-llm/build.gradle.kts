import com.xemantic.json.schema.buildlogic.allTargets

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.plugin.serialization)
    id("xemantic.json.schema.convention")
}

description = "Adapts a JSON Schema to what the tool use (function calling) of an LLM API accepts"

kotlin {

    allTargets()

    sourceSets {

        commonMain {
            dependencies {
                api(project(":xemantic-json-schema-core"))
            }
        }

        commonTest {
            dependencies {
                // only GeneratedSchemaTest needs the generator, to adapt what it really generates
                implementation(project(":xemantic-json-schema-generator"))
                implementation(libs.kotlin.test)
                implementation(libs.xemantic.kotlin.test)
            }
        }

    }

}
