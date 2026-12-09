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
| [xemantic-json-schema-annotations](xemantic-json-schema-annotations) | The annotations describing a `@Serializable` Kotlin class with JSON Schema keywords. It depends on `kotlinx-serialization-core` only, so a library defining just the model can use them without the generator. |
| [xemantic-json-schema-serializers](xemantic-json-schema-serializers) | The serializers of common types which kotlinx.serialization does not cover, like `java.math.BigDecimal`, describing them with the annotations. It does not depend on the generator either. |
| [xemantic-json-schema-generator](xemantic-json-schema-generator) | Generates the schema of a `@Serializable` Kotlin class, e.g. for AI/LLM tool use (function calling). The successor of [xemantic-ai-tool-schema](https://github.com/xemantic/xemantic-ai-tool-schema). |
| [xemantic-json-schema-llm](xemantic-json-schema-llm) | Adapts a schema, generated or not, to what the tool use of an LLM API accepts, e.g. the strict modes of the OpenAI and the Claude API. It also defines a tool from an annotated `@Serializable` class: its name, description, input schema and `strict` flag — the logic shared by the SDKs of the LLM APIs, which write the envelope of their own. |

Tools built on the model live in modules of their own,
so that a project needing only the schema representation does not pull them in.

See the [comparison with kotlinx-schema](docs/kotlinx-schema-comparison.md) for how this project differs from it.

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
A keyword whose value holds schemas, like the `dependencies` of draft-07, overrides `diagnostics(value, pointer, vocabulary)` instead,
to report them with the same vocabulary: `schema.diagnostics(vocabulary, pointer)`.
[xemantic-openapi](https://github.com/xemantic/xemantic-openapi) declares the keywords of OpenAPI this way.

### Building a schema

Build a schema with the DSL:

```kotlin
val schema = JsonSchema(JsonType.Object) {
    properties(
        "name" to JsonSchema(JsonType.String) { minLength = 1 },
        "birthDate" to JsonSchema(JsonType.String, JsonType.Null) { format = SchemaFormat.Date },
        "age" to JsonSchema(JsonType.Integer) { minimum(0) },
        "tags" to JsonSchema(JsonType.Array) { items = JsonSchema(JsonType.String) }
    )
    required("name")
    additionalProperties = Schema.False
}

val described = schema.copy { description = "A person" }
```

The `properties`, `required` and `enum` functions add to what was set before, so they can be called more than once,
and `const`, `default`, `minimum`, `maximum`, `exclusiveMinimum`, `exclusiveMaximum` and `multipleOf`
take a Kotlin value instead of a `JsonElement` or a `JsonNumber`.
The `extensions` take only the keys starting with `x-`, and the `unknownProperties` only the other ones,
none of them of a keyword the schema already holds — a schema which would not be decoded back as it was encoded fails to build.

### Walking a schema

```kotlin
schema.subschemas() // the direct subschemas, by JSON Pointer: /properties/name, /properties/birthDate, …
schema.walk() // the schema and the subschemas of all its levels, each with its JSON Pointer
schema.resolve("#/\$defs/Address") // the subschema a local reference refers to, percent-decoded, or null
schema.mapSubschemas { pointer, subschema -> subschema } // a copy with the direct subschemas replaced

val refs = schema.walk().mapNotNull { (it.second as? JsonSchema)?.ref }.toList()
```

A name is written in a JSON Pointer with `escapeJsonPointer()`, and read from it with `unescapeJsonPointer()`.

`toString()` of a schema renders it as pretty-printed JSON.
The builders, factories and `copy` are generated by [xemantic-kotlin-data-api](https://github.com/xemantic/xemantic-kotlin-data-api),
so the model can gain new keywords without breaking binary compatibility.

### Tested against

The JSON Schema 2020-12 meta-schemas, the OpenAPI 3.1 schema dialect,
and schemas of [SchemaStore](https://www.schemastore.org/) (e.g. the ones of `package.json` and of a GitHub workflow),
are decoded and encoded back unchanged, on every target — see [the test corpus](xemantic-json-schema-core/src/commonTest/corpus/README.md).

## Generating a schema from a Kotlin class

The `xemantic-json-schema-generator` module generates the schema of any class marked as `@Serializable`,
according to [kotlinx.serialization](https://kotlinlang.org/docs/serialization.html).
The serial descriptors are built at compile time, so no reflection is involved, and it works on every target.

Its main use is the [tool use](https://docs.anthropic.com/en/docs/build-with-claude/tool-use)
([function calling](https://platform.openai.com/docs/guides/function-calling)) of Large Language Models:
the schema of a tool input is generated from the class the input is decoded into,
so the two cannot drift apart.

In `build.gradle.kts` add:

```kotlin
plugins {
    kotlin("multiplatform") version "2.5.0" // (or jvm for jvm-only project)
    kotlin("plugin.serialization") version "2.5.0"
}

dependencies {
    implementation("com.xemantic.json:xemantic-json-schema-generator:0.0.1")
}
```

Describe the class with the annotations of the `com.xemantic.json.schema.annotation` package.
They come with the generator, but live in the `xemantic-json-schema-annotations` module,
so a library which only defines the annotated classes can depend on `com.xemantic.json:xemantic-json-schema-annotations` alone:

```kotlin
@Serializable
@SerialName("address")
@Title("The full address")
@Description("An address of a person or an organization")
data class Address(
    val street: String,
    val city: String,
    @Description("A postal code not limited to particular country")
    @MinLength(3)
    @MaxLength(10)
    val postalCode: String,
    @Pattern("[a-z]{2}")
    val countryCode: String,
    @Format(Format.EMAIL)
    val email: String? = null,
    val registeredAt: Instant,
    val status: AddressStatus
)

@Title("Address status")
@Description("The verification status of an address")
enum class AddressStatus {
    PENDING_VERIFICATION,
    VERIFIED,
    INVALID
}
```

and call `jsonSchemaOf()`:

```kotlin
val schema: JsonSchema = jsonSchemaOf<Address>()
```

The result is a `JsonSchema` of the core module, which serializes to:

```json
{
  "type": "object",
  "title": "The full address",
  "description": "An address of a person or an organization",
  "properties": {
    "street": {
      "type": "string"
    },
    "city": {
      "type": "string"
    },
    "postalCode": {
      "type": "string",
      "description": "A postal code not limited to particular country",
      "minLength": 3,
      "maxLength": 10
    },
    "countryCode": {
      "type": "string",
      "pattern": "[a-z]{2}"
    },
    "email": {
      "type": ["string", "null"],
      "format": "email"
    },
    "registeredAt": {
      "type": "string",
      "format": "date-time"
    },
    "status": {
      "type": "string",
      "title": "Address status",
      "description": "The verification status of an address",
      "enum": [
        "PENDING_VERIFICATION",
        "VERIFIED",
        "INVALID"
      ]
    }
  },
  "required": [
    "street",
    "city",
    "postalCode",
    "countryCode",
    "registeredAt",
    "status"
  ]
}
```

The schema describes what the `Json` format of kotlinx.serialization encodes and decodes:

* a nullable type admits `null`, and a property is required unless it has a default value,
* a class referred by a property is defined once, in the `definitions` of the root schema, and referred with `$ref`,
* a sealed hierarchy becomes a `oneOf` of its subclasses, each requiring the `const` of its discriminator,
  and so does an interface, or an open class, whose subclasses are registered in a `SerializersModule`,
* a `Map` becomes an object whose `additionalProperties` is the schema of the map values,
* a value class becomes the schema of the value it wraps,
* an unsigned type (`UInt`, `ULong`, …) becomes an integer with the `minimum` of `0`.

An annotation which does not apply to the type of its property, like `@MinLength` on an `Int`,
fails the generation with an `IllegalArgumentException` naming the path of the property, instead of being ignored.
See the tests of the [generator](xemantic-json-schema-generator/src/commonTest/kotlin/generator) for all the use cases.

### Annotations

| Annotation | Applies to | Keyword |
|------------|------------|---------|
| `@Title`, `@Description` | anything | `title`, `description` |
| `@Default("10")`, `@Examples("10", "100")` | anything | `default`, `examples` — the string itself for a property serialized as a string, a JSON value otherwise |
| `@SchemaDeprecated`, `@ReadOnly`, `@WriteOnly` | anything | `deprecated`, `readOnly`, `writeOnly` |
| `@MinLength`, `@MaxLength` | strings | `minLength`, `maxLength` |
| `@Pattern`, `@Encoding(Encoding.BASE64)`, `@ContentMediaType` | strings | `pattern`, `contentEncoding`, `contentMediaType` |
| `@Format(Format.EMAIL)`, `@Format(Format.INT64)` | strings, integers and numbers | `format` |
| `@Min("0")`, `@Max("1", exclusive = true)`, `@MultipleOf("0.01")` | integers and numbers | `minimum`, `maximum`, `exclusiveMinimum`, `exclusiveMaximum`, `multipleOf` — JSON number literals, written as they are |
| `@MinItems`, `@MaxItems`, `@UniqueItems` | lists | `minItems`, `maxItems`, `uniqueItems` |
| `@MinProperties`, `@MaxProperties`, `@KeyPattern` | maps | `minProperties`, `maxProperties`, and the `pattern` of the `propertyNames` |
| `@ItemTitle`, `@ItemDescription` | lists and maps | the `title` and the `description` of the items |

Any other annotation of a list, or a map, describes its items: `@Pattern` on a `List<String>` is the pattern of each string.
An annotation of a type argument (`List<@Pattern("…") String>`) is not visible to kotlinx.serialization,
so the annotations target only properties and classes, and such a use does not compile.

A length, or a number of items or properties, which is negative fails the generation, like a misapplied annotation.

A property of the `JsonElement` type of kotlinx.serialization is described as any JSON (`{}`),
a `JsonObject` as any object, and a `JsonArray` as any array.
The keys of a `Map` which are not any strings are described with `propertyNames`:
an `enum` of the names of an enum, or of `true` and `false`, and a `pattern` of an integer.
A key which `Json` does not encode as a string, like a class, fails the generation.

The annotations are `@MetaSerializable` ones:
a class annotated with any of them is serializable, even without the `@Serializable` annotation.

### Configuring the generator

`jsonSchemaOf()` is a shortcut of `JsonSchemaGenerator.schemaOf()`, using the default `JsonSchemaGenerator`.
A configured one is created like a `Json`, and reused:

```kotlin
val generator = JsonSchemaGenerator {
    additionalProperties = false // forbids the properties which are not declared, as preferred by the OpenAI API
    inlineRefs = true            // repeats the schema of a class in place, instead of referring its definition
    dialect = JsonSchemaDialect.DRAFT_2020_12 // defines the schemas in $defs, instead of definitions
    explicitNulls = false        // a nullable property is absent instead of null, like Json { explicitNulls = false }
    classDiscriminator = "kind"  // like Json { classDiscriminator = "kind" }
    serializersModule = module   // resolves the contextual serializers and the subclasses of interfaces
    formats = mapOf("com.example.Link" to SchemaFormat.Uri) // the format of a type serialized as a string, by serial name
    definitionName = { it.substringAfterLast('.') }   // names the definitions
}

val schema = generator.schemaOf<Address>()
```

The `formats` add to the ones of the types known to the generator, like `kotlin.uuid.Uuid` or `kotlin.time.Instant`.

The options named like the ones of `Json` should have the same values as in the `Json` instance decoding the described data,
so a generator created from that instance takes them from it:

```kotlin
val json = Json {
    explicitNulls = false
    classDiscriminator = "kind"
    serializersModule = module
    namingStrategy = JsonNamingStrategy.SnakeCase
}

val generator = JsonSchemaGenerator(json) {
    additionalProperties = false
}
```

The `namingStrategy` renames the properties of the schema the way `Json` renames them in the data.
No other option of the `Json` is taken into account.

The title and the description of a schema come from the `@Title` and the `@Description` of the class, and are replaced with `copy`:

```kotlin
val schema = generator.schemaOf<Address>().copy {
    title = "Shipping address"
}
```

### Decimal and monetary values

A type serialized as a string, like a decimal number, is described by the annotations on the descriptor of its serializer.
For JVM-only projects the `xemantic-json-schema-serializers` module (`com.xemantic.json:xemantic-json-schema-serializers`, not a dependency of the generator)
provides the `BigDecimalSerializer` of `java.math.BigDecimal`,
which adds the `description` and the `pattern` to the schema of such a property,
keeps the scale of the number (`1.10` stays `1.10`), and refuses to decode a string which does not match that pattern, like `1e5` —
see [JavaBigDecimalToSchemaTest](xemantic-json-schema-generator/src/jvmTest/kotlin/serialization/JavaBigDecimalToSchemaTest.kt).
The [Money](xemantic-json-schema-generator/src/commonTest/kotlin/test/Money.kt) class of the tests shows how to do the same for a type of your own, on every target.
See also the [xemantic-ai-money](https://github.com/xemantic/xemantic-ai-money) project for a ready solution packaged as a library.

### Migrating from xemantic-ai-tool-schema

* The dependency `com.xemantic.ai:xemantic-ai-tool-schema` becomes `com.xemantic.json:xemantic-json-schema-generator`,
  and the package `com.xemantic.ai.tool.schema` becomes `com.xemantic.json.schema`.
* The annotations moved from the `com.xemantic.ai.tool.schema.meta` package to `com.xemantic.json.schema.annotation`.
* `jsonSchemaOf()` returns the `JsonSchema` of the core module, and takes no parameters:
  * `jsonSchemaOf<T>(additionalProperties = false, inlineRefs = true)` becomes
    `JsonSchemaGenerator { additionalProperties = false; inlineRefs = true }.schemaOf<T>()`, with the generator kept and reused,
  * `jsonSchemaOf<T>(title = "…", description = "…")` becomes `jsonSchemaOf<T>().copy { title = "…"; description = "…" }`,
  * `generateSchema(descriptor)` becomes `JsonSchemaGenerator.schemaOf(descriptor)`.
  The former model (`ObjectSchema`, `StringSchema`, `JsonSchema.Ref`, …) is gone:
  every keyword is a property of the one `JsonSchema` class, e.g. `schema.properties` or `schema.ref`.
* The annotations take names and literals instead of enums and Kotlin numbers:
  `@Format(StringFormat.EMAIL)` becomes `@Format(Format.EMAIL)`, and `@FormatString("x")` becomes `@Format("x")`,
  `@Encoding(ContentEncoding.BASE64)` becomes `@Encoding(Encoding.BASE64)`,
  `@Min(0.0)` and `@MinInt(0)` become `@Min("0")`, likewise `@Max` and `@MultipleOf`.
* The parameter of `@Pattern` is named `value`, like the one of every other annotation, instead of `regex`.
* The annotations do not target types anymore: an annotation of a type, like `List<@Pattern("…") String>`, was silently ignored.
* The `BigDecimalSerializer` moved to the `com.xemantic.json:xemantic-json-schema-serializers` module, which has to be added as a dependency,
  and to the `com.xemantic.json.schema.serialization` package.
  It keeps the trailing zeros (`1.10` instead of `1.1`), and decodes only what its `pattern` admits.
* The generated JSON differs where the former one contradicted the serialized data:
  * a nullable type admits `null` — use `JsonSchemaGenerator { explicitNulls = false }` for nullable properties which are omitted instead,
  * a subclass of a sealed hierarchy is generated in place, with its discriminator declared and required,
    instead of the `allOf` of a discriminator and a `$ref`, which no instance could satisfy together with `additionalProperties: false`,
  * `@MultipleOf` is not ignored anymore, and neither is the type of the values of a `Map`,
  * an unsigned type (`UInt`, `ULong`, …) has the `minimum` of `0`,
  * with `inlineRefs`, a class used twice is repeated twice, and a class referring to itself is still defined and referred.
* An annotation which does not apply to its property fails the generation, see above,
  and so does a negative `@MinLength`, `@MaxLength`, `@MinItems` or `@MaxItems`.

## Adapting a schema to an LLM API

The APIs of the LLM providers do not accept the same schemas as the input of a tool,
and their strict modes, which guarantee an input valid against the schema, accept only a subset of JSON Schema each.
The `xemantic-json-schema-llm` module adapts a schema to a `ToolSchemaProfile`:

```kotlin
dependencies {
    implementation("com.xemantic.json:xemantic-json-schema-llm:0.0.1")
}
```

```kotlin
val schema = generator.schemaOf<SearchFlights>()

val forOpenAi = schema.adaptedTo(ToolSchemaProfile.OPENAI_STRICT)
val forClaude = schema.adaptedTo(ToolSchemaProfile.CLAUDE_STRICT)
```

| Profile | For | What it does |
|---------|-----|--------------|
| `PORTABLE` | a model of an unknown provider, not strict | Repeats the referred schemas in place, says `oneOf` as `anyOf`, and moves the constraints of numbers, lengths, sizes and map keys to the description. Keeps the keywords it cannot say another way (`not`, `if`, `patternProperties`, …). |
| `OPENAI_STRICT` | the [strict mode](https://developers.openai.com/api/docs/guides/structured-outputs) of the OpenAI API | Requires every property, an optional one admitting `null` instead, forbids additional properties, defines the schemas in `$defs`, and says a reference with a description next to it as an `anyOf`. |
| `CLAUDE_STRICT` | the [strict tool use](https://platform.claude.com/docs/en/build-with-claude/structured-outputs) of the Claude API | Forbids additional properties, and moves the constraints the API rejects (`minimum`, `maxLength`, …) to the description. |
| `GEMINI_OPENAPI` | the `parameters` of a function declaration of the Gemini API | Writes a Schema Object of OpenAPI 3.0: `nullable` instead of the `null` type, `enum` instead of `const`, and no references. |

What a profile does not accept is rewritten when it can be said another way, and fails the adaptation otherwise,
with an `IllegalArgumentException` naming the JSON Pointer of the cause —
the result is never a schema the API would reject for a reason the profile knows:

* a `Map` (`additionalProperties` with a schema) fails in every profile but `PORTABLE` — use a list of key and value entries,
* a class referring to itself fails where it cannot be said: in `PORTABLE` and `GEMINI_OPENAPI`, which repeat it in place, and in `CLAUDE_STRICT`,
* a sealed class as the input of a tool itself, not as a property of it, fails in every profile but `PORTABLE`,
* `CLAUDE_STRICT` fails above 24 optional properties, or 16 properties of a union type.

`adaptedTo` fails with the first problem it finds, while `adaptationProblems` returns all of them without failing,
e.g. to check the schema of an MCP tool, which is not yours to fix one problem at a time:

```kotlin
schema.adaptationProblems(ToolSchemaProfile.CLAUDE_STRICT).forEach {
    println("${it.pointer}: ${it.message}") // /properties/labels: A map (additionalProperties with a schema) is not accepted: …
}
```

The adapted schema is what is sent to the model, while the input of the tool is still best validated against the original one, which keeps the constraints.

With `OPENAI_STRICT` the model sends `null` for an optional property it leaves out,
so the `Json` decoding the input needs `coerceInputValues = true` to use the default value of a property which is not nullable.

The rules follow the documentation of the providers as of 2026-12-09, and were not verified against the live APIs.
A profile is a set of rules, so when a provider changes what it accepts, or for a provider without a profile here,
copy the closest one of `ToolSchemaProfile.BUILT_IN` and change it:

```kotlin
val profile = ToolSchemaProfile.CLAUDE_STRICT.copy {
    name = "CLAUDE_STRICT_WITH_MINIMUM"
    described = described!! - "minimum" // the keyword is kept, instead of being moved to the description
}
```

The Gemini `parametersJsonSchema` and the OpenAI-compatible APIs of other providers (e.g. Alibaba Model Studio) take a JSON Schema — use `PORTABLE` for them.

## Defining a tool from a Kotlin class

The same `xemantic-json-schema-llm` module brings the generator and the adaptation together,
as the logic the SDKs of the LLM APIs share:
a `ToolDefinition` holds what every API asks for, and the SDK writes it in the envelope of its API.

```kotlin
@Serializable
@SerialName("get_weather")
@Description("Returns the weather of a city")
class GetWeather(
    @Description("The name of the city")
    val city: String
)

val tool = toolDefinitionOf<GetWeather>()
```

* the `name` is the serial name of the class, made a name the APIs accept: at most 64 letters, digits, underscores and hyphens,
  any other character becoming an underscore (`com.example.GetWeather` becomes `com_example_GetWeather`) —
  a longer name fails instead of being cut, as two classes of one package would get the same name,
* the `description` is the `@Description` of the class, taken out of the schema,
* the `inputSchema` is the generated schema, with all the other annotations,
* a `name` and a `description` passed to `toolDefinitionOf` replace the ones of the class.

The input of a tool is an object, so a sealed class, a nullable class or a primitive type fails with an `IllegalArgumentException` —
make it a property of a class.

Use a generator created from the `Json` decoding the input, if it is not the default one,
and adapt the definition to the API, which sets the schema and the `strict` flag together:

```kotlin
val generator = JsonSchemaGenerator(json)

val tool = generator.toolDefinitionOf<GetWeather>()
    .adaptedTo(ToolSchemaProfile.CLAUDE_STRICT) // tool.strict is true
```

## Development

See [DEVELOPMENT.md](DEVELOPMENT.md) for the documentation conventions,
and for maintenance notes on updating the gradle wrapper and the project dependencies.
