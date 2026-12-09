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
@file:OptIn(InternalJsonSchemaApi::class)

package com.xemantic.json.schema

import com.xemantic.kotlin.test.assert
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.encodeToJsonElement
import org.intellij.lang.annotations.Language
import kotlin.test.Test

/**
 * The keywords of a made-up specification extending JSON Schema, the way OpenAPI does.
 */
private val Nullable = SchemaKeyword("nullable", StrictBooleanSerializer)

private val Owner = SchemaKeyword("x-owner", StrictStringSerializer)

/**
 * The boolean `exclusiveMinimum` of OpenAPI 3.0: a keyword [JsonSchema] declares, but with a value of another type.
 */
private val BooleanExclusiveMinimum = SchemaKeyword("exclusiveMinimum", StrictBooleanSerializer)

/**
 * A keyword whose value is an object with diagnostics of its own.
 */
private object Discriminator : SchemaKeyword<Map<String, String>> {

    override val name: String = "discriminator"

    override val serializer: KSerializer<Map<String, String>> = MapSerializer(
        String.serializer(), StrictStringSerializer
    )

    override fun diagnostics(
        value: Map<String, String>,
        pointer: String
    ): List<SchemaDiagnostic> = (value.keys - "propertyName").map { key ->
        SchemaDiagnostic {
            this.pointer = "$pointer/$key"
            keyword = key
            kind = SchemaDiagnosticKind.UNKNOWN_KEYWORD
            message = "Unknown keyword '$key'"
        }
    }

}

/**
 * A keyword whose value holds schemas, like the `dependencies` of draft-07.
 */
private object Dependencies : SchemaKeyword<Map<String, Schema>> {

    override val name: String = "dependencies"

    override val serializer: KSerializer<Map<String, Schema>> = MapSerializer(String.serializer(), Schema.serializer())

    override fun diagnostics(
        value: Map<String, Schema>,
        pointer: String,
        vocabulary: List<SchemaKeyword<*>>
    ): List<SchemaDiagnostic> = value.flatMap { [name, schema] -> schema.diagnostics(vocabulary, "$pointer/$name") }

}

private val vocabulary = listOf(Nullable, Owner, BooleanExclusiveMinimum, Discriminator)

class SchemaKeywordTest {

    private fun decode(@Language("json") json: String): JsonSchema = Json.decodeFromString<Schema>(json) as JsonSchema

    @Test
    fun `should keep the keywords of other specifications in unknownProperties`() {
        // given
        val json = """
            {
              "type": "string",
              "nullable": true,
              "discriminator": { "propertyName": "kind" },
              "xml": { "name": "pet" },
              "externalDocs": { "url": "https://example.com" },
              "example": "foo"
            }
        """.trimIndent()

        // when
        val schema = decode(json)

        // then
        assert(schema.unknownProperties!!.keys == setOf("nullable", "discriminator", "xml", "externalDocs", "example"))
        assert(Json.encodeToJsonElement<Schema>(schema) == Json.parseToJsonElement(json))
    }

    @Test
    fun `should read the value of a keyword of another specification`() {
        // when
        val schema = decode("""{"nullable":true,"discriminator":{"propertyName":"kind"},"x-owner":"me"}""")

        // then
        assert(schema[Nullable] == true)
        assert(schema[Discriminator] == mapOf("propertyName" to "kind"))
        // a keyword starting with x- is read from the extensions
        assert(schema[Owner] == "me")
    }

    @Test
    fun `should read an absent keyword and one of an invalid value as null`() {
        // when
        val schema = decode("""{"nullable":"yes","x-owner":7}""")

        // then
        assert(schema[Nullable] == null)
        assert(schema[Owner] == null)
        assert(schema[Discriminator] == null)
    }

    @Test
    fun `should read a declared keyword whose value is of the type of another specification`() {
        // when
        val schema = decode("""{"minimum":0,"exclusiveMinimum":true}""")

        // then
        assert(schema.exclusiveMinimum == null)
        assert(schema[BooleanExclusiveMinimum] == true)
    }

    @Test
    fun `should build a schema with keywords of another specification`() {
        // when
        val schema = JsonSchema(JsonType.String) {
            this[Nullable] = true
            this[Owner] = "me"
            this[Discriminator] = mapOf("propertyName" to "kind")
        }

        // then
        assert(schema[Nullable] == true)
        assert(schema.unknownProperties!!.keys == setOf("nullable", "discriminator"))
        assert(schema.extensions == mapOf("x-owner" to JsonPrimitive("me")))
        assert(
            schema == decode(
                """{"type":"string","nullable":true,"x-owner":"me","discriminator":{"propertyName":"kind"}}"""
            )
        )
    }

    @Test
    fun `should change and remove keywords of another specification when copying`() {
        // given
        val schema = decode("""{"nullable":true,"x-owner":"me","foo":1}""")

        // when
        val copy = schema.copy {
            this[Nullable] = this[Nullable] != true
            this[Owner] = null
        }

        // then
        assert(copy == decode("""{"nullable":false,"foo":1}"""))
        assert(copy.extensions == null)
    }

    @Test
    fun `should report keywords of another specification as unknown without its vocabulary`() {
        // given
        val schema = decode("""{"nullable":true,"properties":{"a":{"discriminator":{"propertyName":"kind"}}}}""")

        // when
        val diagnostics = schema.diagnostics()

        // then
        assert(diagnostics.map { "${it.kind} ${it.pointer}" } == listOf(
            "UNKNOWN_KEYWORD /nullable",
            "UNKNOWN_KEYWORD /properties/a/discriminator"
        ))
    }

    @Test
    fun `should not report the keywords of the given vocabulary`() {
        // given
        val schema = decode(
            """
            {
              "nullable": true,
              "x-owner": "me",
              "minimum": 0,
              "exclusiveMinimum": true,
              "properties": { "a": { "discriminator": { "propertyName": "kind" } } }
            }
            """.trimIndent()
        )

        // when
        val diagnostics = schema.diagnostics(vocabulary)

        // then
        assert(diagnostics.isEmpty())
    }

    @Test
    fun `should report invalid values of the keywords of the given vocabulary`() {
        // given
        val schema = decode(
            """
            {
              "nullable": "yes",
              "x-owner": 7,
              "exclusiveMinimum": "0",
              "nulable": true,
              "items": { "discriminator": { "propertyName": "kind", "mapping": "none" } }
            }
            """.trimIndent()
        )

        // when
        val diagnostics = schema.diagnostics(vocabulary)

        // then
        assert(
            diagnostics == listOf(
                SchemaDiagnostic {
                    pointer = "/nullable"
                    keyword = "nullable"
                    kind = SchemaDiagnosticKind.INVALID_VALUE
                    message = "Invalid value of 'nullable': Expected a JSON boolean"
                },
                // not a boolean either, so it is reported as the keyword JsonSchema declares
                SchemaDiagnostic {
                    pointer = "/exclusiveMinimum"
                    keyword = "exclusiveMinimum"
                    kind = SchemaDiagnosticKind.INVALID_VALUE
                    message = "Invalid value of 'exclusiveMinimum': Expected a JSON number, but was: \"0\""
                },
                SchemaDiagnostic {
                    pointer = "/nulable"
                    keyword = "nulable"
                    kind = SchemaDiagnosticKind.UNKNOWN_KEYWORD
                    message = "Unknown keyword 'nulable'"
                },
                SchemaDiagnostic {
                    pointer = "/x-owner"
                    keyword = "x-owner"
                    kind = SchemaDiagnosticKind.INVALID_VALUE
                    message = "Invalid value of 'x-owner': Expected a JSON string, but was: 7"
                },
                // the diagnostics of the keyword itself
                SchemaDiagnostic {
                    pointer = "/items/discriminator/mapping"
                    keyword = "mapping"
                    kind = SchemaDiagnosticKind.UNKNOWN_KEYWORD
                    message = "Unknown keyword 'mapping'"
                }
            )
        )
    }

    @Test
    fun `should report the schemas held by a keyword with the given vocabulary`() {
        // given
        val schema = decode("""{"dependencies": {"card": {"nullable": true, "min_length": 1}}}""")

        // when
        val diagnostics = schema.diagnostics(vocabulary + Dependencies)

        // then
        assert(diagnostics.map { it.pointer to it.kind } == listOf(
            "/dependencies/card/min_length" to SchemaDiagnosticKind.MISSPELLED_KEYWORD
        ))
    }

}
