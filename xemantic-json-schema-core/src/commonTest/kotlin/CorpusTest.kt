/*
 * Copyright 2026 Kazimierz Pogoda / Xemantic
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.xemantic.json.schema

import com.xemantic.kotlin.test.assert
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlin.test.Test

/**
 * Reads the real-world schemas of the test corpus, see `src/commonTest/corpus/README.md`.
 * The corpus is embedded by the `generateTestCorpus` task, so that this test runs on every target.
 */
class CorpusTest {

    /**
     * A schema found in a document, at the [pointer].
     */
    private class Located(val pointer: String, val element: JsonElement) {
        override fun toString(): String = pointer
    }

    @Test
    fun `should decode the SchemaStore schemas losslessly`() {
        // given
        val schemas = SCHEMASTORE_SCHEMAS.map { Located(it, Json.parseToJsonElement(readCorpus("schemastore/$it.json"))) }

        // when
        val failures = schemas.mapNotNull { it.roundTripFailure() }

        // then
        assert(failures.isEmpty())
    }

    @Test
    fun `should diagnose the SchemaStore schemas`() {
        // given
        val schemas = SCHEMASTORE_SCHEMAS.map { Located(it, Json.parseToJsonElement(readCorpus("schemastore/$it.json"))) }

        // when
        val diagnostics = schemas.flatMap { located ->
            Json.decodeFromJsonElement(Schema.serializer(), located.element).diagnostics().map {
                it.copy { pointer = located.pointer + it.pointer }
            }
        }

        // then
        val summary = diagnostics
            .groupingBy { "${it.kind} ${it.keyword}" }
            .eachCount()
            .entries.sortedBy { it.key }.associate { it.toPair() }
        assert(summary == SCHEMASTORE_DIAGNOSTICS)
    }

    @Test
    fun `should decode the JSON Schema 2020-12 meta-schemas losslessly without diagnostics`() {
        listOf(
            "schema",
            "meta-core",
            "meta-applicator",
            "meta-unevaluated",
            "meta-validation",
            "meta-meta-data",
            "meta-format-annotation",
            "meta-format-assertion",
            "meta-content"
        ).forEach { name ->
            assertLosslessWithoutDiagnostics("json-schema-2020-12/$name.json")
        }
    }

    @Test
    fun `should decode the OpenAPI 3_1 schema dialect losslessly without diagnostics`() {
        listOf("dialect-base", "meta-base").forEach { name ->
            assertLosslessWithoutDiagnostics("openapi-3.1/$name.json")
        }
    }

    private fun assertLosslessWithoutDiagnostics(path: String) {
        // given
        val element = Json.parseToJsonElement(readCorpus(path))

        // when
        val failure = Located(path, element).roundTripFailure()
        val diagnostics = Json.decodeFromJsonElement(Schema.serializer(), element).diagnostics()

        // then
        assert(failure == null)
        assert(diagnostics.isEmpty())
    }

    private fun Located.roundTripFailure(): String? {
        val schema = try {
            Json.decodeFromJsonElement(Schema.serializer(), element)
        } catch (e: Exception) {
            return "$pointer: cannot decode: ${e.message}"
        }
        val encoded = Json.encodeToJsonElement(Schema.serializer(), schema)
        return if (encoded == element) null else "$pointer: encoded differently: $encoded"
    }

}

private val SCHEMASTORE_SCHEMAS = listOf(
    "dependabot-2.0",
    "github-workflow",
    "package",
    "prettierrc",
    "pyproject"
)

/**
 * What the SchemaStore schemas, written for JSON Schema draft-07, use, which is not JSON Schema 2020-12:
 * the `dependencies` of draft-07, and the keywords of the tools reading these schemas.
 */
private val SCHEMASTORE_DIAGNOSTICS = mapOf(
    "UNKNOWN_KEYWORD dependencies" to 2,
    "UNKNOWN_KEYWORD markdownDescription" to 28,
    "UNKNOWN_KEYWORD tsType" to 2
)
