# xemantic-json-schema

Kotlin multiplatform JSON Schema model, parser and serializer

[<img alt="Maven Central Version" src="https://img.shields.io/maven-central/v/com.xemantic.json/xemantic-json-schema-core">](https://central.sonatype.com/artifact/com.xemantic.json/xemantic-json-schema-core)
[<img alt="GitHub Release Date" src="https://img.shields.io/github/release-date/xemantic/xemantic-json-schema">](https://github.com/xemantic/xemantic-json-schema/releases)
[<img alt="license" src="https://img.shields.io/github/license/xemantic/xemantic-json-schema?color=blue">](https://github.com/xemantic/xemantic-json-schema/blob/main/LICENSE)

[<img alt="GitHub Actions Workflow Status" src="https://img.shields.io/github/actions/workflow/status/xemantic/xemantic-json-schema/build-main.yml">](https://github.com/xemantic/xemantic-json-schema/actions/workflows/build-main.yml)
[<img alt="GitHub branch check runs" src="https://img.shields.io/github/check-runs/xemantic/xemantic-json-schema/main">](https://github.com/xemantic/xemantic-json-schema/actions/workflows/build-main.yml)
[<img alt="GitHub commits since latest release" src="https://img.shields.io/github/commits-since/xemantic/xemantic-json-schema/latest">](https://github.com/xemantic/xemantic-json-schema/commits/main/)
[<img alt="GitHub last commit" src="https://img.shields.io/github/last-commit/xemantic/xemantic-json-schema">](https://github.com/xemantic/xemantic-json-schema/commits/main/)

[<img alt="GitHub contributors" src="https://img.shields.io/github/contributors/xemantic/xemantic-json-schema">](https://github.com/xemantic/xemantic-json-schema/graphs/contributors)
[<img alt="GitHub commit activity" src="https://img.shields.io/github/commit-activity/t/xemantic/xemantic-json-schema">](https://github.com/xemantic/xemantic-json-schema/commits/main/)
[<img alt="GitHub code size in bytes" src="https://img.shields.io/github/languages/code-size/xemantic/xemantic-json-schema">]()
[<img alt="GitHub Created At" src="https://img.shields.io/github/created-at/xemantic/xemantic-json-schema">](https://github.com/xemantic/xemantic-json-schema/commits)
[<img alt="kotlin version" src="https://img.shields.io/badge/dynamic/toml?url=https%3A%2F%2Fraw.githubusercontent.com%2Fxemantic%2Fxemantic-json-schema%2Fmain%2Fgradle%2Flibs.versions.toml&query=versions.kotlin&label=kotlin">](https://kotlinlang.org/docs/releases.html)
[<img alt="discord users online" src="https://img.shields.io/discord/811561179280965673">](https://discord.gg/vQktqqN2Vn)
[![Bluesky](https://img.shields.io/badge/Bluesky-0285FF?logo=bluesky&logoColor=fff)](https://bsky.app/profile/xemantic.com)

## Why?

We were struggling to find a Kotlin JSON schema library which would check all the points:

* Multiplatform
* Kotlin serialization
* Minimal footprint
* Extensibility to driver other tools based on it

## Modules

| Module | Purpose |
|--------|---------|
| [xemantic-json-schema-core](xemantic-json-schema-core) | The schema representation alone: the model, its lossless JSON serialization and the `diagnostics()` of what decoding did not recognize. |

Tools built on the model live in modules of their own,
so that a project needing only the schema representation does not pull them in.

## Usage

In `build.gradle.kts` add:

```kotlin
dependencies {
    implementation("com.xemantic.json:xemantic-json-schema-core:0.0.1")
}
```

Read a schema, e.g. one of the `components/schemas` of an OpenAPI specification:

```kotlin
val schema = Json.decodeFromString<Schema>(
    $$"""
    {
      "type": "object",
      "properties": {
        "temperature": { "type": "number", "minimum": 0, "maximum": 2, "nullable": true },
        "model": { "$ref": "#/components/schemas/ModelIds", "description": "The model" }
      },
      "required": ["model"],
      "x-oaiMeta": { "name": "Request" }
    }
    """
)
```

A schema is either a `JsonSchema` object, or one of the boolean schemas, `Schema.True` and `Schema.False`.
`JsonSchema` declares every keyword of [JSON Schema 2020-12](https://json-schema.org/draft/2020-12), and only these,
and all of them apply regardless of `type`, as they do in real-world specifications.

Reading is lenient and lossless:

* a keyword starting with `x-` is kept in `extensions`,
* any other keyword which is not one of JSON Schema (like the `nullable` of OpenAPI 3.0),
  or one of an invalid value (like the boolean `exclusiveMinimum` of OpenAPI 3.0), is kept in `unknownProperties`,
* numbers keep their exact literal (`JsonNumber`), and the JSON `null` of `const` or `default` differs from an absent keyword,

so encoding a decoded schema gives back an equal JSON object.
To find out what was not recognized, ask for the diagnostics:

```kotlin
schema.diagnostics().forEach { println("${it.pointer}: ${it.message}") }
// e.g. /properties/items/min_items: Unknown keyword 'min_items', did you mean 'minItems'?
```

### Keywords of other specifications

A specification built on JSON Schema, like OpenAPI, adds keywords of its own.
The model does not declare them, so that it does not grow with every specification using it.
Instead, a library of such a specification declares each of its keywords as a `SchemaKeyword` — a name and a serializer —
which reads the value from where decoding kept it, sets it when a schema is built, and makes it known to the diagnostics:

```kotlin
val Nullable = SchemaKeyword("nullable", Boolean.serializer())

// usually wrapped in extension properties by the library
val JsonSchema.nullable: Boolean? get() = this[Nullable]
var JsonSchemaBuilder.nullable: Boolean?
    get() = this[Nullable]
    set(value) { this[Nullable] = value }

val temperature = JsonSchema(JsonType.Number) { nullable = true }
temperature.nullable // true
temperature.diagnostics() // /nullable: Unknown keyword 'nullable'
temperature.diagnostics(vocabulary = listOf(Nullable)) // nothing
```

A keyword whose name starts with `x-` is read from the `extensions`, any other one from the `unknownProperties`,
also when `JsonSchema` declares a keyword of the same name, but of another type.
A keyword whose value is an object with unknown properties of its own implements the `SchemaKeyword` interface,
to report them in `diagnostics(value, pointer)`.
[xemantic-openapi](https://github.com/xemantic/xemantic-openapi) declares the keywords of OpenAPI this way.

### Building a schema

Build a schema with the DSL:

```kotlin
val schema = JsonSchema(JsonType.Object) {
    properties(
        "name" to JsonSchema(JsonType.String) { minLength = 1 },
        "birthDate" to JsonSchema(JsonType.String, JsonType.Null) { format = StringFormat.Date },
        "age" to JsonSchema(JsonType.Integer) { minimum = JsonNumber(0) },
        "tags" to JsonSchema(JsonType.Array) { items = JsonSchema(JsonType.String) }
    )
    required("name")
    additionalProperties = Schema.False
}

val described = schema.copy { description = "A person" }
```

`toString()` of a schema renders it as pretty-printed JSON.
The builders, factories and `copy` are generated by [xemantic-kotlin-data-api](https://github.com/xemantic/xemantic-kotlin-data-api),
so the model can gain new keywords without breaking binary compatibility.

### Tested against

The JSON Schema 2020-12 meta-schemas, the OpenAPI 3.1 schema dialect,
and schemas of [SchemaStore](https://www.schemastore.org/) (e.g. the ones of `package.json` and of a GitHub workflow),
are decoded and encoded back unchanged, on every target — see [the test corpus](xemantic-json-schema-core/src/commonTest/corpus/README.md).

## Development

See [DEVELOPMENT.md](DEVELOPMENT.md) for the documentation conventions,
and for maintenance notes on updating the gradle wrapper and the project dependencies.
