rootProject.name = "xemantic-json-schema"

pluginManagement {
    includeBuild("build-logic")
}

include(
    "xemantic-json-schema-core",
    "xemantic-json-schema-annotations",
    "xemantic-json-schema-serializers",
    "xemantic-json-schema-generator",
    "xemantic-json-schema-llm"
)
