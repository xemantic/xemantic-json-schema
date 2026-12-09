# CLAUDE.md

This file captures only what cannot be inferred from the codebase itself.

## Rules for editing this file

Both developers and AI agents are expected to add entries as they encounter surprises.

- **Add an entry** when you encounter something unexpected: a build quirk, a non-obvious constraint, a dependency gotcha, or any behavior that would surprise the next agent or developer.
- **Add an entry** when a developer flags an anti-pattern produced by AI — describe the anti-pattern and the preferred alternative.
- **Do not** add codebase overviews, directory listings, or anything discoverable by reading the source.
- Keep entries concise: the lesson and its non-obvious *why*, grouped under a heading if a theme emerges.
  Name a symbol or test as a pointer, but don't restate what its source comment already says.

## Conventions

### Markdown authoring

Markdown files use [semantic line breaks](https://sembr.org/):
break a line after a sentence,
and optionally at clause boundaries within a long sentence,
so that diffs stay meaningful and reviewable.

There is no column width limit —
never reflow or hard-wrap a paragraph to fit some character count.
Modern editors soft-wrap Markdown visually,
see [DEVELOPMENT.md](DEVELOPMENT.md#markdown-soft-wrapping-in-the-ide) for how to enable it.

### Kotlin Multiplatform

- Code in `commonMain` ships to JVM, JS, Wasm and Native, so it must never reach for `java.*`, `javax.*` or any other JVM-only type (`java.util.ArrayDeque`, `File`, `Thread`, `System.currentTimeMillis`, …), even when dev runs default to `jvmTest`.
  Use the Kotlin stdlib equivalents (`kotlin.collections.ArrayDeque`, `kotlin.time.TimeSource`, `kotlinx.coroutines`), and isolate a genuinely JVM-only API behind `expect`/`actual`.
- `MutableMap.putIfAbsent` is JVM-only and not in the common stdlib.
  For "put only if the key is absent" use `getOrPutIfMissing(key) { value }` (Kotlin 2.4, `@ExperimentalStdlibApi`), not `getOrPut` — `getOrPut` also recomputes when the stored value is `null`, conflating "missing" with "null" ([KEEP-0457](https://github.com/Kotlin/KEEP/blob/main/proposals/stdlib/KEEP-0457-alternative-behavior-for-map-getOrElse.md)).
- Place `@OptIn(...)` at the narrowest scope — on the statement or expression using the experimental API, not on the enclosing function.
  Annotating the whole function silently opts every other call in its body into the same API, hiding future accidental usages.
- Context-sensitive resolution (`-Xcontext-sensitive-resolution`, set in the convention plugin) looks a bare name up in the expected type *itself*, never in its sealed subclasses:
  for a `SerialKind` only `ENUM` and `CONTEXTUAL` resolve, while `PrimitiveKind.STRING` or `StructureKind.LIST` must stay qualified.
- A backtick-quoted identifier (e.g. a test name) must not contain CR, LF, or any of ``` ` \ < > [ ] / . : ; * ? " | , # ( ) & ~ @ $ { } ```.
  The JVM accepts most of them, but Native and JS reject them with `Name contains illegal characters: …`, so the strict rules govern — keep to alphanumerics, `_`, `-`, space and `!`.

### Backward and forward compatibility

- The model must read documents written for older *and* newer versions of a specification, and write them back unchanged.
  A value from a set the specification may extend later (type names, formats, …) is therefore never a bare `enum`:
  an enum cannot hold a value it was not compiled with, and an `UNKNOWN` entry forgets the literal, which breaks the lossless round trip.
- Model such a value like `JsonType` and `SchemaFormat`: a sealed class carrying the literal as its `name`, a `data object` per known value, and an `Unknown` fallback (the pattern of anthropic-sdk-kotlin), serialized by a strict hand-written `KSerializer` through an `of(name)` factory.
  `Unknown`'s constructor stays `internal`, so a known literal can only ever become its object — `Unknown("string")` next to `JsonType.String` would break equality and the duplicate check of `type`.
- `of(name)` maps the literals with a `when`, never with a list of the objects kept in the companion:
  on the JVM, touching an object first initializes the sealed superclass, whose companion would then build the list while that object is still uninitialized, and hold `null` in its place.
- The objects shadow `kotlin.String`, `Boolean`, `Number` and `Array` inside the class body, so write the stdlib types fully qualified there.
- An unknown value is kept, never acted on as if understood: a validator fails closed on it, and `diagnostics()` may report it (`UNKNOWN_VALUE`), but decoding never rejects it.
- Falling back to `unknownProperties` (see `Serialization.kt`) is for a keyword value of a wrong *shape*; a well-formed value the model merely does not know yet belongs in the typed property as `Unknown`.

### Tests

- **Write the failing test first.**
  For any newly found bug, edge case or use case, add a test that reproduces it *before* touching the implementation, watch it fail, then make it pass.
  Add it at the narrowest level that exercises the behavior — an end-to-end test can pass while the bug hides in an untested combination.
  Scratch tests used to probe behavior are fine, but replace them with a named regression test before finishing.
- Tests keep the `// given`, `// when`, `// then` comment structure — AI agents tend to omit it.
  In a functional-style test where the setup is inlined into the action, `// given` may be omitted, but `// when` and `// then` stay.
  The exception is a test which reads naturally as a single `assert(...)` line (see the `failureOf` tests of `AnnotationsTest`):
  write it as that one line, without any of the comments, instead of a local variable padded with them.
- Assert a boolean expression with `assert(expr)` from `com.xemantic.kotlin.test` — it is power-assert-instrumented in the convention plugin (`build-logic`), so a failure prints every subvalue of the expression.
  Do not fall back to `assertEquals` / `assertTrue` / `assertNotNull` from `kotlin.test`, which discard that information.
- Never assert on wall-clock time (a ratio or a bound) in `commonTest`: it runs on every target under whatever CI load there is, and fails with no code change.
  To guard against, say, quadratic backtracking, feed an input large enough that the regression hangs for minutes while the correct code takes milliseconds.

### Working with AI agents

- In Claude Code "auto mode", never commit on your own — leave the changes in the working tree so the developer can review the diff first, and commit only when explicitly asked.
- The copyright year range (e.g. 2025-2026) is applied on autosave — a new file uses only the current year.

## Known gotchas

- After upgrading the Gradle wrapper, `jvmTest` may fail with `NoSuchFileException: build/test-results/jvmTest/binary/in-progress-results-generic.bin`, because the results of the previous Gradle version are stale — delete `build/test-results` (or run `clean`) and retry.
- The `rootPackageJson` and `wasmRootPackageJson` tasks do not track yarn `resolution(...)` entries as inputs,
  so after changing them the lock files stay stale unless these tasks are forced with `--rerun`
  (see the comment above `npmResolutions` in `build.gradle.kts` for the full command).
- Dependabot alerts on `kotlin-js-store/yarn.lock` and `kotlin-js-store/wasm/yarn.lock` concern only the Kotlin/JS test tooling (mocha, karma, webpack),
  none of which ships in the published artifacts —
  dismiss them on GitHub as "vulnerable code is not actually used" instead of forcing versions via yarn resolutions,
  which pins majors the tooling never declared support for.
- The `Reporter option 'alsoWithHtml' has no effect` warning printed by JS/Wasm test tasks
  comes from JetBrains' own `kotlin-web-helpers` npm package ([kotlin-web-helpers#11](https://github.com/Kotlin/kotlin-web-helpers/issues/11)) —
  nothing in this build causes it and there is no knob to suppress it, so leave it alone.
- The published coordinates are the *module* names (`com.xemantic.json:xemantic-json-schema-core`), never the name of the root project, which publishes nothing —
  renaming a module therefore breaks the `includeBuild` substitution of [xemantic-openapi](https://github.com/xemantic/xemantic-openapi), which matches on these coordinates.
- A new module applies `xemantic.json.schema.convention` *after* `kotlin.multiplatform` in its `plugins { }` block, declares `allTargets()`,
  and is added to `include(...)` in `settings.gradle.kts` and to the `dokka(project(...))` aggregation of the root `build.gradle.kts` —
  without the latter it builds and publishes, but silently disappears from the documentation.
- A module declares only the targets it has sources for (the serializers module is `jvm()` only, its single serializer being of a JVM type):
  a target without sources compiles as `NO-SOURCE` and produces no klib, so `build` passes while `publishToMavenCentral` fails with `FileNotFoundException: …-iosArm64Main-….klib` —
  only the builds of `main` and of a release publish, so neither a local build nor the build of a pull request shows it.
  A module depending on it does so from the matching source set (`jvmTest` of the generator), never from a common one.
- `kotlin-js-store` stays in the root: the yarn lock files are per build, not per module.
- ABI validation uses the Kotlin Gradle plugin's built-in `abiValidation()`, not the standalone binary-compatibility-validator plugin, so `apiDump` / `apiCheck` do not exist —
  after an intended public API change run `./gradlew updateKotlinAbi`, which rewrites both `<module>/api/*.api` (JVM) and `<module>/api/*.klib.api` (all non-JVM targets); `check` runs `checkKotlinAbi`.
  Run `updateKotlinAbi` in a Gradle invocation of its own: together with `build` or `check` it fails with `Property has implicit dependency`,
  since `checkKotlinAbi` reads the dump files the update writes without depending on it.
- After a fresh Gradle daemon starts, the first build reports `configuration cache cannot be reused because file '.../caches/jreleaser/jreleaser/<version>/marker.txt' has changed` —
  the JReleaser plugin bumps a banner counter in that file behind Gradle's back on every configuration,
  so the cache is invalidated once per daemon lifetime and reused normally afterwards; it is harmless.
- `versionCatalogUpdate` reports `invocation of 'Task.project' at execution time is unsupported with the configuration cache` and discards the cache entry —
  the version-catalog-update plugin is not configuration-cache compatible yet; the task still updates `libs.versions.toml` correctly, so ignore the warning.
- The Gradle configuration cache is enabled (`gradle.properties`), so a task action (`doLast { … }`) must not call a function declared in the build script — the script object is not serializable.
  Inline the logic or move the helper into `buildSrc` / an included build, and register tasks with `tasks.register(...)` rather than the `by tasks.registering` delegate.
- `@DataApi` classes must live in `commonMain`: the plugin generates their builders in one KSP pass over the common code, and it reports a class in any other source set as having no builder.
- The last property of a `@DataApi` class with no required property must not be a function (`definitionName` of `JsonSchemaGeneratorConfiguration` therefore precedes `formats`):
  inside the module `Name { … }` would be ambiguous between the constructor and the generated factory, and KSP rejects it.
- A generated builder property is always nullable, and holds a value only inside `copy { }`, which starts from the copied instance —
  the block of `JsonSchemaGenerator { }` is such a copy, so a collection option cannot be extended with `+=`.
  This is why `formats` holds only the additions to `BUILT_IN_FORMATS` — design a new collection option the same way.
- The KDoc of a `@DataApi` property is copied verbatim into the generated builder, which imports only the types its signatures use —
  a link to a type the KDoc merely mentions (`[JsonClassDiscriminator]`, `[Format]`) is unresolved there, so write it with its qualified name: `[Format][com.xemantic.json.schema.annotation.Format]`.
- Every non-JVM target this module declares must also be published by the `@DataApi` annotations (`xemantic-kotlin-data-api-annotations`, added by its Gradle plugin), or dependency resolution fails for that target —
  this is why the `androidNative*` targets were dropped.
- The serialization of the model is hand-written (`Serialization.kt`), not generated by `@Serializable`: decoding has to be lenient per keyword —
  a value of a wrong type goes to `unknownProperties` instead of failing the whole document — and the primitive serializers are strict on purpose,
  since kotlinx's own ones coerce, e.g. `"5"` to a `Long`, which would break the lossless round trip.
  A new keyword needs a property in the class *and* an entry in its keyword table, and, when it holds schemas, in `subschemas()` (`Diagnostics.kt`).
- `JsonSchema` declares the keywords of JSON Schema only — never add one of a specification built on it (OpenAPI, …), however common.
  Such a keyword stays in `unknownProperties`, and the library of that specification declares it as a `SchemaKeyword` (see `SchemaKeywordTest`),
  so the model does not have to change for its clients.
- The annotations module depends on `kotlinx-serialization-core` only, never on the model or the generator (the model is a test dependency, for `FormatTest`) —
  a library defining just the annotated classes must be able to use it alone.
- The serializers module (`BigDecimalSerializer`) depends on the annotations only, never on the generator, for the same reason —
  a serializer is applied where the class is declared; the generator only tests the schema it produces (`JavaBigDecimalToSchemaTest`).
- An annotation therefore cannot take a value of the model as its parameter (a `SchemaFormat`, a `JsonNumber`, a `JsonElement`), only its literal as a `String` —
  the known formats are `const val`s of the `Format` annotation itself, so a format added to `SchemaFormat` needs a constant there, and in `FormatTest`.
- kotlinx.serialization does not keep the annotations of type arguments (`List<@Pattern("…") String>`) in the serial descriptors,
  which is why the annotations of a list, or a map, property flow to its items (`ofItems()`).
  It does not keep the annotation of any other type use either (`val name: @Title("…") String`), so a new annotation never targets `AnnotationTarget.TYPE` — it would compile and be silently ignored.
- A new annotation needs an entry in `schemaAnnotationName()` of the generator, or it is silently ignored where it does not apply,
  and one in `SerialDescriptorTest` of the annotations module.
- A hand-written serializer of a class of our own which has to carry the annotations of that class (see `Money` in the tests) takes them from the descriptor of the generated serializer:
  mark the class with `@KeepGeneratedSerializer` and read `generatedSerializer().descriptor` — never the old `@Serializer(forClass = …)` object.
  It applies only to a class we can annotate and whose descriptor should mirror it; a type of another library (`BigDecimalSerializer`) lists the annotations by hand.
- Since Kotlin 2.5.0 with kotlinx.serialization 1.13.0, `@KeepGeneratedSerializer`, the `annotations` of a descriptor builder, and reading a descriptor (`elementsCount`, `nullable`, …) need no `@OptIn(ExperimentalSerializationApi::class)` —
  AI agents still add it from habit, and the compiler does not flag a superfluous opt-in, so strip it and see whether a `needs opt-in` warning appears.
  `@SerialInfo`, `PolymorphicKind`, `getContextualDescriptor`, `@JsonClassDiscriminator` and the internal `buildSerialDescriptor` still need theirs.
- `Json.parseToJsonElement` accepts an unquoted text (`ten`) as a literal, which is then encoded as invalid JSON — a value parsed from an annotation is checked with `isJson()`.
- A function rewriting a schema lists every keyword holding subschemas, like `subschemas()` and `mapSubschemas()` (`Diagnostics.kt`) — `JsonSchemaTest` checks that the two agree, so a new such keyword needs an entry in both.
  `walk()` and `resolve()` are built on `subschemas()`, so they follow it.
- `JsonSchema` fails to build with `extensions` or `unknownProperties` which would not survive a round trip (`ObjectCodec.requireLossless`) —
  a keyword of a declared name is still fine in `unknownProperties` when its value is of another type, as long as the typed property is not set too.
- The descriptors of `JsonElement` and of its subclasses (kotlinx.serialization) do not describe what they hold — the one of `JsonElement` is `SEALED` with no subclasses to read —
  so the generator matches them by serial name (`JSON_VALUE_TYPES`) before dispatching on the kind.
- The key of a `Map` is described from its descriptor (`keySchema()` of the generator), as `Json` writes a number, a boolean or an enum key as a string —
  a new kind of key which `Json` encodes as a string needs a case there, or it fails the generation.
- The rules of a `ToolSchemaProfile` (the llm module) come from the documentation of the providers, dated in its KDoc, and no test calls a live API —
  when a provider changes what it accepts, update the rule, the date, and the table of the README together.
  `refSiblings = false` of `OPENAI_STRICT` (no keyword next to `$ref`) comes from the behavior of the official Python SDK, not from the documentation.
- The adaptation (`Adaptation.kt`) never throws: what cannot be adapted is recorded with `report(…)`, and the adaptation goes on, so that `adaptationProblems` finds everything —
  after a `report` leave the schema as it is and `return`, or carry on, but never recurse into what was reported (a schema referring to itself would not end).
  `adaptedTo` throws the first problem, so the order of the checks is the order of the messages the tests pin.
- `ToolSchemaProfile` is a `@DataApi` class, not an enum, so that clients copy and change a built-in profile —
  a new rule is a new property with a default keeping the behavior of the existing profiles, and a new built-in profile is added to `BUILT_IN`.
- The llm module depends on the generator for `toolDefinitionOf` only: `adaptedTo` works on the model alone, so that it adapts any schema, e.g. the one of an MCP tool —
  keep `Adaptation.kt` and `ToolSchemaProfile.kt` free of generator and annotation imports.
- `ToolDefinition` is not a wire format: each SDK (anthropic-sdk-kotlin, openai-sdk-kotlin) has a tool type with the envelope and the options of its API, built from it —
  so it holds only what all the APIs share, and never gains a property of one provider.
- The serial name of a generic class carries no type arguments, so `Box<Int>` and `Box<String>` have the same `toolName`.
- An adapter closing objects (`additionalProperties: false`) must skip a schema with `anyOf` or `allOf`:
  the keyword sees only the `properties` next to it, so a closed union forbids every property of its alternatives.
- With `explicitNulls`, the generator admits `null` for an inlined nullable sealed class as an alternative of `oneOf`, not only in `type` —
  `null` matching none of the subclasses would fail `oneOf` otherwise.
- A class is identified in the generator by its descriptor (`SerialDescriptor.key`), never by its serial name, which the instantiations of a generic class share.
- The generated JSON is what the users of the generator send to LLM APIs as tool definitions, so a change of it is never a refactoring:
  the tests ported from xemantic-ai-tool-schema pin it, e.g. the schemas are defined in `definitions`, not `$defs`, unless the `dialect` is `DRAFT_2020_12`.
- The codec machinery of `Serialization.kt` and `Diagnostics.kt` is public behind `@InternalJsonSchemaApi` only to be shared with [xemantic-openapi](https://github.com/xemantic/xemantic-openapi), which builds its whole document model on it —
  it is absent from the documented API, but a change of it breaks that project, so build `../xemantic-openapi` too, against this checkout: `./gradlew jvmTest --include-build ../xemantic-json-schema` there —
  without the flag it resolves the published artifact, and passes whatever changed here.
- kotlinx.serialization encodes a *decoded* number literal of a `JsonElement` by its parsed value, so `1e-9` becomes `1.0E-9` on the JVM and `1.0` becomes `1` on JS, while `JsonElement` equality compares the literals —
  every stored JSON value is therefore encoded through `keepingNumbers()` (`Serialization.kt`), which turns the literals into `JsonUnquotedLiteral`s, written verbatim.
  Only a JS test run shows the problem for values like `1.0`, which the corpus does not contain.
- The SchemaStore schemas of the test corpus are JSON Schema draft-07, not 2020-12 — `CorpusTest` pins what they use beyond it (`SCHEMASTORE_DIAGNOSTICS`),
  so a change of these numbers is a change of how the model reads real-world schemas, not noise.
- The test corpus holds schemas only: a document which merely contains schemas (an OpenAPI specification, …) needs knowledge of its specification to find them,
  so it is the corpus of the library of that specification — the OpenAI specification moved to xemantic-openapi for this reason.
- A `Regex` used with `matches()` in `commonMain` must be explicitly anchored (`^(?:a|b)$`) when it contains a top-level alternation:
  Kotlin/JS resolves `matches` through the leftmost match, so the first branch wins on a prefix and the whole-input check fails (`0x1F` matched `[0-9]+|0x[0-9a-fA-F]+` as `0`) — the JVM backtracks across the branches and never shows it,
  so a JVM-only test run is not enough evidence for a regex change.
- A `commonMain` `Regex` applied to untrusted input must not repeat a group (`(?:_?[0-9])*`):
  `java.util.regex` matches each repetition one stack frame deeper, so a few thousand repetitions throw `StackOverflowError` — an `Error` nothing catches.
  Repeat a character class instead (`[0-9_]*`) and check what the group expressed by hand.

## Anti-patterns to avoid

- Do not add content to this file that is already discoverable by reading the source or build scripts — that inflates context without adding signal, reducing AI agent task success rates (see [arxiv 2602.11988](https://arxiv.org/abs/2602.11988)).
