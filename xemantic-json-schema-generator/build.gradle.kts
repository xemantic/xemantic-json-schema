import com.xemantic.json.schema.buildlogic.allTargets

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.plugin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.xemantic.kotlin.data.api)
    id("xemantic.json.schema.convention")
}

description = "Generates the JSON Schema of a @Serializable Kotlin class, e.g. for AI API tool use"

kotlin {

    allTargets()

    sourceSets {

        commonMain {
            dependencies {
                api(project(":xemantic-json-schema-core"))
                api(project(":xemantic-json-schema-annotations"))
            }
        }

        commonTest {
            dependencies {
                implementation(libs.kotlin.test)
                implementation(libs.xemantic.kotlin.test)
            }
        }

        jvmTest {
            dependencies {
                // only JavaBigDecimalToSchemaTest needs the serializers, to show the schema they produce
                implementation(project(":xemantic-json-schema-serializers"))
            }
        }

    }

}
