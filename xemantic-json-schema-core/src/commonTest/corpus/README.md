# Test corpus

Real-world schemas, which `CorpusTest` decodes, encodes back, and lints.
Each file is pinned to an exact version, so that the expectations of the test stay stable.

The `generateTestCorpus` task embeds every `.json` file here in `commonTest` as string literals,
so that the test runs on every target, including the ones without a filesystem.

| Directory | Source | License |
|---|---|---|
| [schemastore](schemastore) | `package`, `github-workflow`, `pyproject`, `dependabot-2.0` and `prettierrc` of [SchemaStore](https://github.com/SchemaStore/schemastore/tree/bd52f06239f8a1caca3eb2a77b86b965f53c11bd/src/schemas/json), commit `bd52f06` (2026-12-08), all written for JSON Schema draft-07 | [Apache-2.0](schemastore/LICENSE) |
| [json-schema-2020-12](json-schema-2020-12) | The [JSON Schema 2020-12](https://json-schema.org/draft/2020-12) meta-schema and its vocabulary meta-schemas, served at `https://json-schema.org/draft/2020-12/schema` and `https://json-schema.org/draft/2020-12/meta/*` | [BSD-3-Clause or AFL-3.0](json-schema-2020-12/LICENSE) |
| [openapi-3.1](openapi-3.1) | The OpenAPI 3.1 schema dialect and its vocabulary meta-schema, served at `https://spec.openapis.org/oas/3.1/dialect/base` and `https://spec.openapis.org/oas/3.1/meta/base` | [Apache-2.0](openapi-3.1/LICENSE) |

To add a schema, put it in a directory of its source, as JSON, together with its license,
add a row to the table above,
and a test to `CorpusTest`.

Only schemas belong here.
A document of a specification built on JSON Schema, which merely contains schemas,
is the corpus of the library of that specification —
e.g. the OpenAPI specification of OpenAI is read by [xemantic-openapi](https://github.com/xemantic/xemantic-openapi).
