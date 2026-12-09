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

package com.xemantic.json.schema.generator

import com.xemantic.json.schema.JsonNumber
import com.xemantic.json.schema.JsonSchema
import com.xemantic.json.schema.SchemaFormat
import com.xemantic.json.schema.annotation.Default
import com.xemantic.json.schema.annotation.Encoding
import com.xemantic.json.schema.annotation.Examples
import com.xemantic.json.schema.annotation.Format
import com.xemantic.json.schema.annotation.ItemDescription
import com.xemantic.json.schema.annotation.ItemTitle
import com.xemantic.json.schema.annotation.KeyPattern
import com.xemantic.json.schema.annotation.Max
import com.xemantic.json.schema.annotation.MaxItems
import com.xemantic.json.schema.annotation.MaxProperties
import com.xemantic.json.schema.annotation.Min
import com.xemantic.json.schema.annotation.MinItems
import com.xemantic.json.schema.annotation.MinLength
import com.xemantic.json.schema.annotation.MinProperties
import com.xemantic.json.schema.annotation.MultipleOf
import com.xemantic.json.schema.annotation.Pattern
import com.xemantic.json.schema.annotation.ReadOnly
import com.xemantic.json.schema.annotation.SchemaDeprecated
import com.xemantic.json.schema.annotation.WriteOnly
import com.xemantic.json.schema.test.sameAsSchema
import com.xemantic.kotlin.test.assert
import com.xemantic.kotlin.test.be
import com.xemantic.kotlin.test.should
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.test.Test
import kotlin.test.assertFailsWith

class AnnotationsTest {

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Measurement(
        @Min("0.50")
        @Max("1e3")
        @MultipleOf("0.01")
        val ratio: Double,
        @Min("-1", exclusive = true)
        @Max("18446744073709551615", exclusive = true)
        @MultipleOf("2")
        val count: Long,
        @Format("semver")
        @Encoding("base58")
        val version: String
    )

    @Test
    fun `should write the number literals of annotations as they are`() {
        // when
        val schema = jsonSchemaOf<Measurement>()

        // then
        schema.properties!!["ratio"] should {
            be<JsonSchema>()
            assert(minimum == JsonNumber("0.50"))
            assert(maximum == JsonNumber("1e3"))
            assert(multipleOf == JsonNumber("0.01"))
        }
        schema.properties!!["count"] should {
            be<JsonSchema>()
            assert(exclusiveMinimum == JsonNumber("-1"))
            assert(exclusiveMaximum == JsonNumber("18446744073709551615"))
            assert(multipleOf == JsonNumber("2"))
            assert(minimum == null)
            assert(maximum == null)
        }
    }

    @Test
    fun `should generate a format and an encoding which are not known ones`() {
        // when
        val schema = jsonSchemaOf<Measurement>()

        // then
        schema.properties!!["version"] should {
            be<JsonSchema>()
            assert(format == SchemaFormat.of("semver"))
            assert(contentEncoding == "base58")
        }
    }

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Query(
        @Default("pending")
        @Examples("pending", "done")
        val status: String = "pending",
        @Default("10")
        @Examples("10", "100")
        val limit: Int = 10,
        @Default("[]")
        val tags: List<String> = emptyList(),
        @SchemaDeprecated
        val legacy: Boolean = false,
        @ItemTitle("A weight")
        @ItemDescription("The weight of a term")
        @Min("0")
        val weights: Map<String, Double> = emptyMap()
    )

    @Test
    fun `should generate default values and examples and deprecation`() {
        // when
        val schema = jsonSchemaOf<Query>()

        // then
        schema sameAsSchema """
            {
              "type": "object",
              "properties": {
                "status": {
                  "type": "string",
                  "default": "pending",
                  "examples": ["pending", "done"]
                },
                "limit": {
                  "type": "integer",
                  "default": 10,
                  "examples": [10, 100]
                },
                "tags": {
                  "type": "array",
                  "default": [],
                  "items": {
                    "type": "string"
                  }
                },
                "legacy": {
                  "type": "boolean",
                  "deprecated": true
                },
                "weights": {
                  "type": "object",
                  "additionalProperties": {
                    "type": "number",
                    "title": "A weight",
                    "description": "The weight of a term",
                    "minimum": 0
                  }
                }
              }
            }
        """.trimIndent()
    }

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Account(
        @ReadOnly
        val id: String,
        @WriteOnly
        val password: String,
        @MinProperties(1)
        @MaxProperties(10)
        @KeyPattern("^[a-z_]+$")
        @Pattern("^\\S+$")
        val labels: Map<String, String>,
        @ReadOnly
        val owner: Owner
    )

    @Serializable
    @SerialName("Owner")
    @Suppress("unused") // it is used to generate schema
    class Owner(
        val name: String
    )

    @Test
    fun `should generate read-only and write-only properties and the constraints of a map`() {
        // when
        val schema = jsonSchemaOf<Account>()

        // then
        schema sameAsSchema $$"""
            {
              "type": "object",
              "properties": {
                "id": {
                  "type": "string",
                  "readOnly": true
                },
                "password": {
                  "type": "string",
                  "writeOnly": true
                },
                "labels": {
                  "type": "object",
                  "additionalProperties": {
                    "type": "string",
                    "pattern": "^\\S+$"
                  },
                  "propertyNames": {
                    "pattern": "^[a-z_]+$"
                  },
                  "minProperties": 1,
                  "maxProperties": 10
                },
                "owner": {
                  "$ref": "#/definitions/Owner",
                  "readOnly": true
                }
              },
              "required": ["id", "password", "labels", "owner"],
              "definitions": {
                "Owner": {
                  "type": "object",
                  "properties": {
                    "name": {
                      "type": "string"
                    }
                  },
                  "required": ["name"]
                }
              }
            }
        """.trimIndent()
    }

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class MisappliedToList(
        @MinProperties(1)
        val names: List<String>
    )

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class NegativeProperties(
        @MinProperties(-1)
        val names: Map<String, String>
    )

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class MisappliedToNumber(
        @MinLength(1)
        val count: Int
    )

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class MisappliedToString(
        @Min("0")
        val name: String
    )

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class MisappliedToMap(
        @MinItems(1)
        val names: Map<String, String>
    )

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class MisappliedInList(
        val items: List<MisappliedToNumber>
    )

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class NotNumber(
        @Min("zero")
        val count: Int
    )

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class NotJson(
        @Default("ten")
        val count: Int = 10
    )

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class BrokenJson(
        @Examples("[1, 2")
        val counts: List<Int> = emptyList()
    )

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class NegativeLength(
        @MinLength(-1)
        val name: String
    )

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class NegativeItems(
        @MaxItems(-5)
        val names: List<String>
    )

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Sized(
        @Format(Format.INT64)
        val id: Long,
        @Format(Format.FLOAT)
        val ratio: Double?
    )

    @Test
    fun `should generate the format of a number`() {
        // when
        val schema = jsonSchemaOf<Sized>()

        // then
        schema sameAsSchema """
            {
              "type": "object",
              "properties": {
                "id": {
                  "type": "integer",
                  "format": "int64"
                },
                "ratio": {
                  "type": ["number", "null"],
                  "format": "float"
                }
              },
              "required": ["id", "ratio"]
            }
        """.trimIndent()
    }

    private inline fun <reified T> failureOf(): String? = assertFailsWith<IllegalArgumentException> {
        jsonSchemaOf<T>()
    }.message

    @Test
    fun `should fail on an annotation which does not apply to the type of the property`() {
        assert(failureOf<MisappliedToNumber>() == "@MinLength does not apply to a number, at $.count")
    }

    @Test
    fun `should fail on a number annotation of a string`() {
        assert(failureOf<MisappliedToString>() == "@Min does not apply to a string, at $.name")
    }

    @Test
    fun `should fail on an array annotation of a map`() {
        assert(failureOf<MisappliedToMap>() == "@MinItems does not apply to a map, at $.names")
    }

    @Test
    fun `should name the path of a misapplied annotation of a nested class`() {
        assert(failureOf<MisappliedInList>() == "@MinLength does not apply to a number, at $.items[*].count")
    }

    @Test
    fun `should fail on a number annotation whose value is not a number`() {
        assert(failureOf<NotNumber>() == "The value of @Min is not a JSON number: 'zero', at $.count")
    }

    @Test
    fun `should fail on a default value which is not JSON`() {
        assert(failureOf<NotJson>() == "The value of @Default is not JSON: 'ten', at $.count")
    }

    @Test
    fun `should fail on an example which is broken JSON`() {
        assert(failureOf<BrokenJson>() == "The value of @Examples is not JSON: '[1, 2', at $.counts")
    }

    @Test
    fun `should fail on a negative length of a string`() {
        assert(failureOf<NegativeLength>() == "The value of @MinLength is negative: -1, at $.name")
    }

    @Test
    fun `should fail on a negative number of items`() {
        assert(failureOf<NegativeItems>() == "The value of @MaxItems is negative: -5, at $.names")
    }

    @Test
    fun `should fail on a negative number of properties`() {
        assert(failureOf<NegativeProperties>() == "The value of @MinProperties is negative: -1, at $.names")
    }

    @Test
    fun `should fail on a map annotation of a list`() {
        assert(failureOf<MisappliedToList>() == "@MinProperties does not apply to a list, at $.names")
    }

}
