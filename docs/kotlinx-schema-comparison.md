# Comparison with kotlinx-schema

[kotlinx-schema](https://github.com/Kotlin/kotlinx-schema) is a JetBrains incubator project
which also models JSON Schema in Kotlin and generates it from Kotlin code.
This document records how it compares with xemantic-json-schema, and why this project keeps a generator of its own.

It describes kotlinx-schema 0.6.0 as of 2026-12-09.
The project is marked experimental, and its README says that "nothing is settled in stone", so recheck before relying on any of this.

## Summary

The two projects overlap, but they start from different goals:

* kotlinx-schema is a *generator* with several sources (KSP, reflection, `SerialDescriptor`) and a model built to hold what it generates.
* xemantic-json-schema is a *model* built to read and write any real-world schema without loss, with a generator and LLM adapters on top of it.

For reading, transforming and writing schemas which were written elsewhere, kotlinx-schema is not an option today:
it does not round-trip them.
For generating the schema of a `@Serializable` class, its serialization-based path reads descriptions only, while ours reads the full set of constraint annotations.
What it offers beyond this project is generation from functions, from KDoc, and from classes which are not serializable.

## Evidence

| Claim | How it was established |
|-------|------------------------|
| The round trip of the OpenAI specification | Run: a scratch project decoding and encoding each schema of the corpus pinned in [xemantic-openapi](https://github.com/xemantic/xemantic-openapi) with `kotlinx-schema-json` 0.6.0. |
| The generator features and limits | Read: the README, `docs/architecture.md`, `docs/serializable.md`, the sources of the serialization introspector and of `FunctionCallingSchemaConfig`, and the open issues. Nothing was executed. |
| The behavior of this project | The tests of this repository. |

## The model: lossless round trip

The model of this project has to read a document written for an older or a newer version of a specification, and write it back unchanged.
`kotlinx-schema-json` was tested for this against the schemas of the OpenAI API specification,
the corpus of xemantic-openapi (`src/commonTest/corpus/openai/openapi.json`):
each schema was decoded and encoded back, and the `JsonElement` trees were compared.

| Entry point | Schemas | Lossless | Lossy | Fail |
|-------------|---------|----------|-------|------|
| `PropertyDefinition`, component schemas | 477 | 106 | 367 | 4 |
| `PropertyDefinition`, inline schemas (parameters, media types) | 540 | 510 | 30 | 0 |
| `JsonSchema`, all of the above | 1017 | 380 | 633 | 4 |
| `JsonSchema`, all components as one `$defs` bundle | 1 | 0 | 0 | 1 |

`explicitNulls = false` made no difference to the `PropertyDefinition` numbers,
and the `main` branch had no changes to the sources of the module since 0.6.0.

The causes, each with how this project handles the same input:

| What kotlinx-schema-json does | Occurrences in the corpus | xemantic-json-schema |
|-------------------------------|---------------------------|----------------------|
| Drops the keywords it does not declare, a limitation its README documents (`@JsonIgnoreUnknownKeys`) | `x-stainless-const` (351), `x-oaiMeta` (198), `example` (165), `x-oaiTypeLabel` (22), `$recursiveAnchor`, `$recursiveRef`, `optional`, `min_items`, `max_items` | Keeps `x-` keywords in `extensions` and any other one in `unknownProperties`, and writes them back. |
| Fails to decode the boolean `exclusiveMinimum` of OpenAPI 3.0 (`Failed to parse literal 'true' as a double value`), which fails the whole document containing it | 4 schemas, and the `$defs` bundle | Decoding is lenient per keyword: a value of a wrong shape goes to `unknownProperties`, and `diagnostics()` reports it. |
| Loses a standard keyword which sits on a type its per-type class does not expect | `format` on an `integer` (13), `default: null` (9), `minItems` on a string (2), `required` on an array (1–2), `discriminator` without `oneOf` or `anyOf` (5) | One `JsonSchema` class declares every keyword, whatever the `type`. |
| Invents a `type` | `"type": "object"` for a schema without a type (259), an inferred `"object"` (6) or `"array"` (5) | An absent keyword stays absent. |
| Rewrites number literals | `maximum: 1` becomes `1.0` (about 40), `enum: [0, 1]` becomes `[0.0, 1.0]`; `minimum: -9223372036854776000` comes back as `-9223372036854775808` | `JsonNumber` keeps the exact literal, and stored JSON values are encoded verbatim. |

The inline schemas fare better only because most of them are a bare `$ref` or a simple typed parameter;
their 30 lossy cases are all `example`.

The consequence is not limited to OpenAPI.
Any tool which reads a schema, changes it and writes it back —
like the adapters of the `xemantic-json-schema-llm` module applied to the schema of an MCP tool —
needs a model which does not lose what it does not understand.

## The generator: `@Serializable` classes

Both projects generate a schema from a `SerialDescriptor`, on every Kotlin target.

| | kotlinx-schema (serialization-based) | xemantic-json-schema |
|---|---|---|
| Descriptions | `@SerialDescription`, or a custom `DescriptionExtractor`; its own `@Description` lacks `@SerialInfo` and is not visible here | `@Description`, `@Title` |
| Constraints (`minimum`, `pattern`, `minItems`, …) | Not read from annotations; available in the hand-written DSL only | `@Min`, `@Max`, `@MultipleOf`, `@MinLength`, `@MaxLength`, `@Pattern`, `@MinItems`, `@MaxItems`, `@UniqueItems`, … |
| Formats | Not derived, as far as the introspector shows | `@Format`, and built-in formats of `Uuid`, `Instant`, `Duration`, `LocalDate`, … |
| Generic classes | `Box<Int>` and `Box<String>` share one definition ([#360](https://github.com/Kotlin/kotlinx-schema/issues/360)); subtypes sharing a `@SerialName` overwrite each other ([#382](https://github.com/Kotlin/kotlinx-schema/issues/382)) | A class is identified by its descriptor, so each instantiation gets a definition. |
| Options taken from `Json` | `classDiscriminator` | `explicitNulls`, `classDiscriminator`, `serializersModule`, `namingStrategy` |
| Sealed and open polymorphism | `oneOf` with a discriminator | `oneOf` with a required `const` discriminator |
| An annotation which does not apply | — | Fails the generation, naming the path. |
| Targets | No `wasmWasi` ([#350](https://github.com/Kotlin/kotlinx-schema/issues/350)) | All targets of the build, `wasmWasi` included. |
| Output | Draft 2020-12 with `$schema`, `$id` and `$defs` | `definitions` by default, the form the tool definitions of xemantic-ai-tool-schema users already send; `$defs` with `dialect = DRAFT_2020_12` |

## What kotlinx-schema offers beyond this project

* **Other sources than `SerialDescriptor`.**
  KSP generates at compile time, with KDoc as the description,
  and JVM reflection describes classes which are not `@Serializable`, including the ones of other libraries.
* **Schemas of functions**, not only of classes: the parameters of a Kotlin function become the input schema of a tool.
* **A function calling envelope** (`FunctionCallingSchema`) with `name`, `description`, `strict` and `parameters`.
* **Descriptions from the annotations of other frameworks** (Jackson, LangChain4j, Koog).
* **`@SchemaIgnore`**, excluding a subtype of a sealed hierarchy.
* **Maintenance by JetBrains**, and a stated possibility that its JSON model moves into kotlinx.serialization.

This project deliberately does not build the first two.
A schema generated from the descriptor describes exactly what `Json` encodes and decodes;
one generated from the source or by reflection can drift from it.

## LLM providers

kotlinx-schema has presets (`Default`, `Strict`, `OpenAPI`) on top of individual switches.
Its `Strict` preset targets the strict mode of the OpenAI API: every field is required, and nullable ones are union types.
Nothing in what was read moves constraints out of a schema, replaces `oneOf`, or rejects a map,
so it has no counterpart of the strict tool use of the Claude API, or of the Schema Object of the Gemini API.

Here the `xemantic-json-schema-llm` module adapts any `JsonSchema` to a `ToolSchemaProfile`
(`PORTABLE`, `OPENAI_STRICT`, `CLAUDE_STRICT`, `GEMINI_OPENAPI`),
either rewriting what the provider does not accept or failing with the JSON Pointer of the cause.
The idea of naming the presets comes from kotlinx-schema;
ours are named by provider, since the strict modes contradict each other and one `Strict` cannot serve them all.

## When to choose which

Choose kotlinx-schema when the schema has to come from something else than a `@Serializable` class:
a function, a class of another library, or KDoc.

Choose xemantic-json-schema when:

* schemas written elsewhere have to be read and written back unchanged (OpenAPI documents, MCP tool schemas),
* the constraints of a tool input are declared with annotations on the serializable class,
* the same tool has to be offered to several LLM providers, each in the form it accepts.

## What would change this assessment

* The JSON model of kotlinx-schema moves into kotlinx.serialization — interoperability with it would then matter more than any difference above.
* Its model starts keeping unknown keywords and exact number literals, and decodes leniently.
* Its serialization-based path reads constraint annotations, and identifies generic classes by descriptor.

If these happen, a thin bridge becomes realistic:
its generator, our annotations through a `DescriptionExtractor`-like extension point, and our adapters after a conversion of the model.
Until then the core model has no equivalent there, and only the generator overlaps.
