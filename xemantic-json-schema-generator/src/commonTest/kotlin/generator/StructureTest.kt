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

import com.xemantic.json.schema.annotation.Description
import com.xemantic.json.schema.annotation.Min
import com.xemantic.json.schema.annotation.MinLength
import com.xemantic.json.schema.test.sameAsSchema
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.should
import kotlinx.serialization.Contextual
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.contextual
import kotlin.jvm.JvmInline
import kotlin.test.Test
import kotlin.test.assertFailsWith

class StructureTest {

    @Test
    fun `should describe the values of a map`() {
        // when
        val schema = jsonSchemaOf<Map<String, List<Int>>>()

        // then
        schema sameAsSchema """
            {
              "type": "object",
              "additionalProperties": {
                "type": "array",
                "items": {
                  "type": "integer"
                }
              }
            }
        """.trimIndent()
    }

    @Serializable
    @JvmInline
    @Description("The id of a user")
    value class UserId(val value: String)

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class User(
        @MinLength(3)
        val id: UserId,
        @Description("The id of the user who invited this one")
        val invitedBy: UserId?
    )

    @Test
    fun `should generate a value class as the value it wraps`() {
        // when
        val schema = jsonSchemaOf<User>()

        // then
        schema sameAsSchema """
            {
              "type": "object",
              "properties": {
                "id": {
                  "type": "string",
                  "description": "The id of a user",
                  "minLength": 3
                },
                "invitedBy": {
                  "type": ["string", "null"],
                  "description": "The id of the user who invited this one"
                }
              },
              "required": ["id", "invitedBy"]
            }
        """.trimIndent()
    }

    @Serializable
    data object Singleton

    @Test
    fun `should generate an object as a schema of an object without properties`() {
        // when
        val schema = jsonSchemaOf<Singleton>()

        // then
        schema sameAsSchema """
            {
              "type": "object"
            }
        """.trimIndent()
    }

    class Stamp(val value: String)

    object StampSerializer : KSerializer<Stamp> {
        override val descriptor = PrimitiveSerialDescriptor("Stamp", PrimitiveKind.STRING)
        override fun serialize(encoder: Encoder, value: Stamp) = encoder.encodeString(value.value)
        override fun deserialize(decoder: Decoder) = Stamp(decoder.decodeString())
    }

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Event(
        @Contextual
        val at: Stamp?
    )

    @Test
    fun `should resolve a contextual serializer in the serializers module`() {
        // given
        val generator = JsonSchemaGenerator {
            serializersModule = SerializersModule {
                contextual(StampSerializer)
            }
        }

        // when
        val schema = generator.schemaOf<Event>()

        // then
        schema sameAsSchema """
            {
              "type": "object",
              "properties": {
                "at": {
                  "type": ["string", "null"]
                }
              },
              "required": ["at"]
            }
        """.trimIndent()
    }

    @Test
    fun `should fail on a contextual serializer which is not registered`() {
        assertFailsWith<IllegalArgumentException> {
            jsonSchemaOf<Event>()
        }.message should {
            have(startsWith("No contextual serializer of "))
            have(endsWith(" is registered in the serializersModule, at $.at"))
        }
    }

    @Serializable
    @SerialName("box")
    @Suppress("unused") // it is used to generate schema
    class Box<T>(val value: T)

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Boxes(
        val ints: Box<Int>,
        val strings: Box<String>,
        val moreInts: Box<Int>?
    )

    @Test
    fun `should define a generic class once per type argument`() {
        // when
        val schema = jsonSchemaOf<Boxes>()

        // then
        schema sameAsSchema $$"""
            {
              "type": "object",
              "properties": {
                "ints": {
                  "$ref": "#/definitions/box"
                },
                "strings": {
                  "$ref": "#/definitions/box2"
                },
                "moreInts": {
                  "anyOf": [
                    {
                      "$ref": "#/definitions/box"
                    },
                    {
                      "type": "null"
                    }
                  ]
                }
              },
              "required": ["ints", "strings", "moreInts"],
              "definitions": {
                "box": {
                  "type": "object",
                  "properties": {
                    "value": {
                      "type": "integer"
                    }
                  },
                  "required": ["value"]
                },
                "box2": {
                  "type": "object",
                  "properties": {
                    "value": {
                      "type": "string"
                    }
                  },
                  "required": ["value"]
                }
              }
            }
        """.trimIndent()
    }

    @Serializable
    @SerialName("leaf")
    @Suppress("unused") // it is used to generate schema
    class Leaf(val name: String)

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Twig(
        val left: Leaf,
        val right: Leaf
    )

    @Test
    fun `should inline a class wherever it is used`() {
        // given
        val generator = JsonSchemaGenerator { inlineRefs = true }

        // when
        val schema = generator.schemaOf<Twig>()

        // then
        val leaf = """
            {
              "type": "object",
              "properties": {
                "name": {
                  "type": "string"
                }
              },
              "required": ["name"]
            }
        """.trimIndent()
        schema sameAsSchema """
            {
              "type": "object",
              "properties": {
                "left": $leaf,
                "right": $leaf
              },
              "required": ["left", "right"]
            }
        """.trimIndent()
    }

    @Serializable
    @SerialName("branch")
    @Suppress("unused") // it is used to generate schema
    class Branch(
        val length: Int,
        val branches: List<Branch>
    )

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Tree(val trunk: Branch)

    @Test
    fun `should define a class referring to itself even when inlining`() {
        // given
        val generator = JsonSchemaGenerator { inlineRefs = true }

        // when
        val schema = generator.schemaOf<Tree>()

        // then
        val branch = $$"""
            {
              "type": "object",
              "properties": {
                "length": {
                  "type": "integer"
                },
                "branches": {
                  "type": "array",
                  "items": {
                    "$ref": "#/definitions/branch"
                  }
                }
              },
              "required": ["length", "branches"]
            }
        """.trimIndent()
        schema sameAsSchema """
            {
              "type": "object",
              "properties": {
                "trunk": $branch
              },
              "required": ["trunk"],
              "definitions": {
                "branch": $branch
              }
            }
        """.trimIndent()
    }

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Counters(
        val count: UInt,
        val total: ULong?,
        val small: UShort,
        val tiny: UByte,
        @Min("1") val positive: UInt
    )

    @Test
    fun `should generate a non-negative integer for an unsigned type`() {
        // when
        val schema = jsonSchemaOf<Counters>()

        // then
        schema sameAsSchema """
            {
              "type": "object",
              "properties": {
                "count": {
                  "type": "integer",
                  "minimum": 0
                },
                "total": {
                  "type": ["integer", "null"],
                  "minimum": 0
                },
                "small": {
                  "type": "integer",
                  "minimum": 0
                },
                "tiny": {
                  "type": "integer",
                  "minimum": 0
                },
                "positive": {
                  "type": "integer",
                  "minimum": 1
                }
              },
              "required": ["count", "total", "small", "tiny", "positive"]
            }
        """.trimIndent()
    }

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class FreeForm(
        @Description("Anything")
        val payload: JsonElement,
        val settings: JsonObject,
        val rows: JsonArray?,
        val scalar: JsonPrimitive,
        val nothing: JsonNull,
        val extras: Map<String, JsonElement> = emptyMap()
    )

    @Test
    fun `should describe free-form JSON by the type it holds`() {
        // when
        val schema = jsonSchemaOf<FreeForm>()

        // then
        schema sameAsSchema """
            {
              "type": "object",
              "properties": {
                "payload": {
                  "description": "Anything"
                },
                "settings": {
                  "type": "object"
                },
                "rows": {
                  "type": ["array", "null"]
                },
                "scalar": {
                  "type": ["string", "number", "boolean", "null"]
                },
                "nothing": {
                  "type": "null"
                },
                "extras": {
                  "type": "object",
                  "additionalProperties": {}
                }
              },
              "required": ["payload", "settings", "rows", "scalar", "nothing"]
            }
        """.trimIndent()
    }

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class MisannotatedFreeForm(@MinLength(1) val payload: JsonElement)

    @Test
    fun `should fail on a constraint of free-form JSON`() {
        assertFailsWith<IllegalArgumentException> {
            jsonSchemaOf<MisannotatedFreeForm>()
        } should {
            have(message == "@MinLength does not apply to a JSON value, at $.payload")
        }
    }

    @Serializable
    @Suppress("unused") // it is used to generate schema
    enum class Color { RED, GREEN }

    @Serializable
    @JvmInline
    value class Slot(val index: UInt)

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Keyed(
        val byColor: Map<Color, Int>,
        val byIndex: Map<Int, String>,
        val bySlot: Map<Slot, String>,
        val byFlag: Map<Boolean, String>,
        val byUser: Map<UserId, String>
    )

    @Test
    fun `should describe the keys of a map which are not any string`() {
        // when
        val schema = jsonSchemaOf<Keyed>()

        // then
        schema sameAsSchema """
            {
              "type": "object",
              "properties": {
                "byColor": {
                  "type": "object",
                  "propertyNames": {
                    "enum": ["RED", "GREEN"]
                  },
                  "additionalProperties": {
                    "type": "integer"
                  }
                },
                "byIndex": {
                  "type": "object",
                  "propertyNames": {
                    "pattern": "^-?[0-9]+$"
                  },
                  "additionalProperties": {
                    "type": "string"
                  }
                },
                "bySlot": {
                  "type": "object",
                  "propertyNames": {
                    "pattern": "^[0-9]+$"
                  },
                  "additionalProperties": {
                    "type": "string"
                  }
                },
                "byFlag": {
                  "type": "object",
                  "propertyNames": {
                    "enum": ["true", "false"]
                  },
                  "additionalProperties": {
                    "type": "string"
                  }
                },
                "byUser": {
                  "type": "object",
                  "additionalProperties": {
                    "type": "string"
                  }
                }
              },
              "required": ["byColor", "byIndex", "bySlot", "byFlag", "byUser"]
            }
        """.trimIndent()
    }

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Point(val x: Int, val y: Int)

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class KeyedByClass(val names: Map<Point, String>)

    @Test
    fun `should fail on a map whose key is not encoded as a string`() {
        assertFailsWith<IllegalArgumentException> {
            jsonSchemaOf<KeyedByClass>()
        } should {
            have(
                message == "The key of a map must be encoded as a string, which '${Point.serializer().descriptor.serialName}' " +
                    "is not: a map of such keys is encoded as an array, at $.names"
            )
        }
    }

}
