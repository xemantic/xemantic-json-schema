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
import com.xemantic.kotlin.test.be
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.sameAsJson
import com.xemantic.kotlin.test.should
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put
import org.intellij.lang.annotations.Language
import kotlin.test.Test
import kotlin.test.assertFailsWith

class JsonSchemaTest {

    private val prettyJson = Json {
        prettyPrint = true
    }

    private fun decode(@Language("json") json: String): Schema = Json.decodeFromString(json)

    private fun Schema.encode(): JsonElement = Json.encodeToJsonElement<Schema>(this)

    private fun roundTrip(@Language("json") json: String) {
        // when
        val encoded = decode(json).encode()

        // then
        assert(encoded == Json.parseToJsonElement(json))
    }

    @Test
    fun `should encode schema built with the DSL`() {
        // given
        val schema: Schema = JsonSchema {
            schema = "https://json-schema.org/draft/2020-12/schema"
            type(JsonType.Object)
            title = "Person"
            properties(
                "name" to JsonSchema {
                    type(JsonType.String)
                    minLength = 1
                },
                "birthDate" to JsonSchema {
                    type(JsonType.String, JsonType.Null)
                    format = StringFormat.Date
                },
                "age" to JsonSchema {
                    type(JsonType.Integer)
                    minimum = JsonNumber(0)
                },
                "role" to JsonSchema {
                    enum("admin", "user")
                }
            )
            required("name")
            additionalProperties = Schema.False
        }

        // when
        val encoded = prettyJson.encodeToString(schema)

        // then
        encoded sameAsJson $$"""
            {
              "$schema": "https://json-schema.org/draft/2020-12/schema",
              "type": "object",
              "title": "Person",
              "properties": {
                "name": {
                  "type": "string",
                  "minLength": 1
                },
                "birthDate": {
                  "type": [
                    "string",
                    "null"
                  ],
                  "format": "date"
                },
                "age": {
                  "type": "integer",
                  "minimum": 0
                },
                "role": {
                  "enum": [
                    "admin",
                    "user"
                  ]
                }
              },
              "additionalProperties": false,
              "required": [
                "name"
              ]
            }
        """.trimIndent()
    }

    @Test
    fun `should encode schema built with the DSL and constructor specified types`() {
        // given
        val schema: Schema = JsonSchema(JsonType.Object) {
            schema = "https://json-schema.org/draft/2020-12/schema"
            title = "Person"
            properties(
                "name" to JsonSchema(JsonType.String) {
                    minLength = 1
                },
                "birthDate" to JsonSchema(JsonType.String, JsonType.Null) {
                    format = StringFormat.Date
                },
                "age" to JsonSchema(JsonType.Integer) {
                    minimum = JsonNumber(0)
                },
                "role" to JsonSchema {
                    enum("admin", "user")
                }
            )
            required("name")
            additionalProperties = Schema.False
        }

        // when
        val encoded = prettyJson.encodeToString(schema)

        // then
        encoded sameAsJson $$"""
            {
              "$schema": "https://json-schema.org/draft/2020-12/schema",
              "type": "object",
              "title": "Person",
              "properties": {
                "name": {
                  "type": "string",
                  "minLength": 1
                },
                "birthDate": {
                  "type": [
                    "string",
                    "null"
                  ],
                  "format": "date"
                },
                "age": {
                  "type": "integer",
                  "minimum": 0
                },
                "role": {
                  "enum": [
                    "admin",
                    "user"
                  ]
                }
              },
              "additionalProperties": false,
              "required": [
                "name"
              ]
            }
        """.trimIndent()
    }

    @Test
    fun `should decode all the keywords regardless of the type`() {
        // given
        val json = $$"""
            {
              "description": "An object without the type keyword",
              "properties": {
                "id": { "$ref": "#/$defs/id", "description": "A sibling of $ref" },
                "tags": { "items": { "type": "string" }, "maxItems": 3 }
              },
              "required": ["id"],
              "$defs": {
                "id": { "type": "string", "format": "uuid" }
              }
            }
        """.trimIndent()

        // when
        val schema = decode(json)

        // then
        schema should {
            be<JsonSchema>()
            have(type == null)
            have(required == listOf("id"))
            have(properties!!["id"] == JsonSchema { ref = $$"#/$defs/id"; description = $$"A sibling of $ref" })
            have(properties["tags"] == JsonSchema { items = JsonSchema { type(JsonType.String) }; maxItems = 3 })
            have(defs == mapOf("id" to JsonSchema { type(JsonType.String); format = StringFormat.Uuid }))
            have(unknownProperties == null)
        }
        roundTrip(json)
    }

    @Test
    fun `should decode boolean schemas`() {
        // given
        val json = """{"properties":{"anything":true,"nothing":false},"additionalProperties":false}"""

        // when
        val schema = decode(json)

        // then
        schema should {
            be<JsonSchema>()
            have(properties == mapOf("anything" to Schema.True, "nothing" to Schema.False))
            have(additionalProperties == Schema.False)
        }
        roundTrip(json)
    }

    @Test
    fun `should decode type as a string or an array`() {
        // when
        val single = decode("""{"type":"string"}""")
        val multiple = decode("""{"type":["string","null"]}""")

        // then
        assert(single == JsonSchema { type(JsonType.String) })
        assert(multiple == JsonSchema { type(JsonType.String, JsonType.Null) })
        roundTrip("""{"type":"string"}""")
        roundTrip("""{"type":["string","null"]}""")
    }

    @Test
    fun `should keep an empty type array as unknown`() {
        // when
        val schema = decode("""{"type":[]}""")

        // then
        schema should {
            be<JsonSchema>()
            have(type == null)
            have(unknownProperties!!.keys == setOf("type"))
        }
        schema.diagnostics() should {
            have(size == 1)
            first() should {
                have(pointer == "/type")
                have(kind == SchemaDiagnosticKind.INVALID_VALUE)
            }
        }
        roundTrip("""{"type":[]}""")
    }

    @Test
    fun `should fail to build a schema of an empty type`() {
        assertFailsWith<IllegalArgumentException> {
            JsonSchema { type = emptySet() }
        } should {
            have(message == "The type of a schema cannot be empty")
        }
    }

    @Test
    fun `should build a schema of the given types`() {
        // when
        val string = JsonSchema(JsonType.String)
        val nullableDate = JsonSchema(JsonType.String, JsonType.Null) {
            format = StringFormat.Date
        }

        // then
        assert(string == JsonSchema { type(JsonType.String) })
        assert(nullableDate == JsonSchema {
            type(JsonType.String, JsonType.Null)
            format = StringFormat.Date
        })
    }

    @Test
    fun `should keep an unknown type next to the known ones`() {
        // when
        val schema = decode("""{"type":["string","float"]}""")

        // then
        assert(schema == JsonSchema { type(JsonType.String, JsonType.of("float")) })
        roundTrip("""{"type":["string","float"]}""")
        roundTrip("""{"type":"float"}""")
    }

    @Test
    fun `should tell an unknown type from a known one in a duplicate check`() {
        // when
        val schema = decode("""{"type":["string","String"]}""")

        // then
        schema should {
            be<JsonSchema>()
            have(type == setOf(JsonType.String, JsonType.of("String")))
        }
    }

    @Test
    fun `should decode a known and an unknown format`() {
        // when
        val known = decode("""{"format":"date-time"}""")
        val unknown = decode("""{"format":"int32"}""")

        // then
        assert(known == JsonSchema { format = StringFormat.DateTime })
        assert(unknown == JsonSchema { format = StringFormat.of("int32") })
        roundTrip("""{"format":"date-time"}""")
        roundTrip("""{"format":"int32"}""")
    }

    @Test
    fun `should keep numbers as written`() {
        // given
        val json = """{"multipleOf":1e-9,"minimum":0,"exclusiveMinimum":-9223372036854776000,"maximum":1.0}"""

        // when
        val schema = decode(json)

        // then
        schema should {
            be<JsonSchema>()
            have(multipleOf == JsonNumber("1e-9"))
            have(minimum == JsonNumber(0))
            have(maximum == JsonNumber("1.0"))
            have(exclusiveMinimum!!.literal == "-9223372036854776000")
            have(exclusiveMinimum.toLongOrNull() == null)
        }
        assert(Json.encodeToString(schema) == json)
    }

    @Test
    fun `should keep numbers of JSON values as written`() {
        // given
        val json = """{"enum":[1.0,1e-9,100000000000000000000000],"default":1.0,"x-limit":2.50,"unknown":[1E+2]}"""

        // when
        val encoded = Json.encodeToString(decode(json))

        // then
        assert(encoded == json)
    }

    @Test
    fun `should tell the JSON null apart from an absent keyword`() {
        // given
        val json = """{"const":null,"examples":[null]}"""

        // when
        val schema = decode(json)

        // then
        schema should {
            be<JsonSchema>()
            have(const == JsonNull)
            have(examples == listOf(JsonNull))
            have(default == null)
        }
        roundTrip(json)
    }

    @Test
    fun `should keep the extensions apart from the unknown keywords`() {
        // given
        val json = $$"""{"type":"string","x-stainless-const":true,"$recursiveRef":"#"}"""

        // when
        val schema = decode(json)

        // then
        schema should {
            be<JsonSchema>()
            have(extensions == mapOf("x-stainless-const" to JsonPrimitive(true)))
            have(unknownProperties == mapOf($$"$recursiveRef" to JsonPrimitive("#")))
        }
        roundTrip(json)
    }

    @Test
    fun `should keep keywords of invalid values as unknown`() {
        // given
        val json = """
            {
              "exclusiveMinimum": true,
              "title": 5,
              "minItems": "1",
              "maxItems": 1.0,
              "type": ["string", "string"],
              "items": [{ "type": "string" }],
              "required": "id"
            }
        """.trimIndent()

        // when
        val schema = decode(json)

        // then
        schema should {
            be<JsonSchema>()
            have(exclusiveMinimum == null)
            have(title == null)
            have(minItems == null)
            have(maxItems == null)
            have(type == null)
            have(items == null)
            have(required == null)
            have(unknownProperties!!.keys == setOf(
                "exclusiveMinimum", "title", "minItems", "maxItems", "type", "items", "required"
            ))
        }
        roundTrip(json)
    }

    @Test
    fun `should report the unrecognized keywords of all the subschemas`() {
        // given
        val schema = decode(
            """
            {
              "type": "object",
              "properties": {
                "a/b": { "type": "array", "min_items": 1, "exclusiveMinimum": true },
                "c": { "anyOf": [{ "optional": true }] }
              }
            }
            """.trimIndent()
        )

        // when
        val diagnostics = schema.diagnostics()

        // then
        assert(
            diagnostics == listOf(
                SchemaDiagnostic {
                    pointer = "/properties/a~1b/min_items"
                    keyword = "min_items"
                    kind = SchemaDiagnosticKind.MISSPELLED_KEYWORD
                    message = "Unknown keyword 'min_items', did you mean 'minItems'?"
                },
                SchemaDiagnostic {
                    pointer = "/properties/a~1b/exclusiveMinimum"
                    keyword = "exclusiveMinimum"
                    kind = SchemaDiagnosticKind.INVALID_VALUE
                    message = "Invalid value of 'exclusiveMinimum': Expected a JSON number, but was: true"
                },
                SchemaDiagnostic {
                    pointer = "/properties/c/anyOf/0/optional"
                    keyword = "optional"
                    kind = SchemaDiagnosticKind.UNKNOWN_KEYWORD
                    message = "Unknown keyword 'optional'"
                }
            )
        )
    }

    @Test
    fun `should report the unknown types but not the unknown formats`() {
        // given
        val schema = decode(
            """
            {
              "type": "object",
              "properties": {
                "a": { "type": ["integer", "int32", "float"], "format": "int32" }
              }
            }
            """.trimIndent()
        )

        // when
        val diagnostics = schema.diagnostics()

        // then
        assert(
            diagnostics == listOf(
                SchemaDiagnostic {
                    pointer = "/properties/a/type"
                    keyword = "type"
                    kind = SchemaDiagnosticKind.UNKNOWN_VALUE
                    message = "Unknown JSON type 'int32'"
                },
                SchemaDiagnostic {
                    pointer = "/properties/a/type"
                    keyword = "type"
                    kind = SchemaDiagnosticKind.UNKNOWN_VALUE
                    message = "Unknown JSON type 'float'"
                }
            )
        )
    }

    @Test
    fun `should report nothing for a schema of known keywords`() {
        // given
        val schema = decode("""{"type":"object","properties":{"a":{"type":"string"}}}""")

        // when
        val diagnostics = schema.diagnostics()

        // then
        assert(diagnostics.isEmpty())
    }

    @Test
    fun `should fail to decode a value which is not a schema`() {
        // when
        val exception = assertFailsWith<SerializationException> {
            decode("42")
        }

        // then
        assert(exception.message == "A schema has to be a JSON object or a boolean, but was: 42")
    }

    @Test
    fun `should copy a schema with changed keywords`() {
        // given
        val schema = JsonSchema {
            type(JsonType.Integer)
            minimum = JsonNumber(0)
        }

        // when
        val copy = schema.copy {
            maximum = JsonNumber(10)
        }

        // then
        assert(copy == JsonSchema { type(JsonType.Integer); minimum = JsonNumber(0); maximum = JsonNumber(10) })
        assert(copy != schema)
    }

    @Test
    fun `should render schema as JSON in toString`() {
        // given
        val schema = JsonSchema {
            type(JsonType.String)
            enum = buildJsonArray { add("a"); addJsonObject { put("b", 1) } }
        }

        // when
        val string = schema.toString()

        // then
        string sameAsJson """
            {
              "type": "string",
              "enum": [
                "a",
                {
                  "b": 1
                }
              ]
            }
        """.trimIndent()
    }

    @Test
    fun `should map every subschema with its pointer`() {
        // given
        val schema = decode($$"""
            {
              "contentSchema": {},
              "properties": {"a/b": {}},
              "patternProperties": {"^x": {}},
              "additionalProperties": {},
              "propertyNames": {},
              "unevaluatedProperties": {},
              "dependentSchemas": {"a": {}},
              "prefixItems": [{}, {}],
              "items": {},
              "contains": {},
              "unevaluatedItems": {},
              "allOf": [{}],
              "anyOf": [{}],
              "oneOf": [{}],
              "not": {},
              "if": {},
              "then": {},
              "else": {},
              "$defs": {"A": {}},
              "definitions": {"B": {}},
              "title": "kept"
            }
        """.trimIndent()) as JsonSchema
        val pointers = mutableListOf<String>()

        // when
        val mapped = schema.mapSubschemas { pointer, _ ->
            pointers += pointer
            Schema.False
        }

        // then
        assert(pointers.sorted() == schema.subschemas().map { it.first }.sorted())
        assert("/properties/a~1b" in pointers)
        assert("/prefixItems/1" in pointers)
        assert(mapped.subschemas().size == pointers.size)
        assert(mapped.subschemas().all { it.second == Schema.False })
        assert(mapped.title == "kept")
    }

}
