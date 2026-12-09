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

import com.xemantic.json.schema.copy
import com.xemantic.json.schema.test.sameAsSchema
import com.xemantic.kotlin.test.assert
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.should
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonClassDiscriminator
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import kotlin.test.Test
import kotlin.test.assertFailsWith

class PolymorphismTest {

    @Serializable
    @SerialName("shape")
    sealed interface Shape

    @Serializable
    @SerialName("circle")
    @Suppress("unused") // it is used to generate schema
    class Circle(val radius: Double) : Shape

    @Serializable
    @SerialName("empty")
    data object Empty : Shape

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Drawing(
        val shape: Shape,
        val circle: Circle
    )

    @Test
    fun `should require the discriminator of each subclass and forbid additional properties per subclass`() {
        // given
        val generator = JsonSchemaGenerator { additionalProperties = false }

        // when
        val schema = generator.schemaOf<Shape>()

        // then
        schema sameAsSchema """
            {
              "type": "object",
              "oneOf": [
                {
                  "type": "object",
                  "properties": {
                    "type": {
                      "const": "circle"
                    },
                    "radius": {
                      "type": "number"
                    }
                  },
                  "required": ["type", "radius"],
                  "additionalProperties": false
                },
                {
                  "type": "object",
                  "properties": {
                    "type": {
                      "const": "empty"
                    }
                  },
                  "required": ["type"],
                  "additionalProperties": false
                }
              ]
            }
        """.trimIndent()
    }

    @Test
    fun `should define a subclass without the discriminator when it is used directly`() {
        // when
        val schema = jsonSchemaOf<Drawing>()

        // then
        schema sameAsSchema $$"""
            {
              "type": "object",
              "properties": {
                "shape": {
                  "$ref": "#/definitions/shape"
                },
                "circle": {
                  "$ref": "#/definitions/circle"
                }
              },
              "required": ["shape", "circle"],
              "definitions": {
                "shape": {
                  "type": "object",
                  "oneOf": [
                    {
                      "type": "object",
                      "properties": {
                        "type": {
                          "const": "circle"
                        },
                        "radius": {
                          "type": "number"
                        }
                      },
                      "required": ["type", "radius"]
                    },
                    {
                      "type": "object",
                      "properties": {
                        "type": {
                          "const": "empty"
                        }
                      },
                      "required": ["type"]
                    }
                  ]
                },
                "circle": {
                  "type": "object",
                  "properties": {
                    "radius": {
                      "type": "number"
                    }
                  },
                  "required": ["radius"]
                }
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should not pass the title and the description of the root schema to the subclasses`() {
        // when
        val schema = jsonSchemaOf<Shape>().copy {
            title = "A shape"
            description = "Any shape"
        }

        // then
        schema should {
            have(title == "A shape")
            have(description == "Any shape")
            have(oneOf!!.none { """"title"""" in it.toString() || """"description"""" in it.toString() })
        }
    }

    @Test
    fun `should name the discriminator as configured`() {
        // given
        val generator = JsonSchemaGenerator { classDiscriminator = "kind" }

        // when
        val schema = generator.schemaOf<Empty>().let { generator.schemaOf<Shape>() }

        // then
        assert(schema.oneOf!!.all { """"kind"""" in it.toString() && """"type": {""" !in it.toString() })
    }

    @OptIn(ExperimentalSerializationApi::class)
    @Serializable
    @JsonClassDiscriminator("species")
    sealed interface Pet

    @Serializable
    @SerialName("parrot")
    @Suppress("unused") // it is used to generate schema
    class Parrot(val words: Int) : Pet

    @Test
    fun `should name the discriminator after the JsonClassDiscriminator annotation`() {
        // when
        val schema = jsonSchemaOf<Pet>()

        // then
        schema sameAsSchema """
            {
              "type": "object",
              "oneOf": [
                {
                  "type": "object",
                  "properties": {
                    "species": {
                      "const": "parrot"
                    },
                    "words": {
                      "type": "integer"
                    }
                  },
                  "required": ["species", "words"]
                }
              ]
            }
        """.trimIndent()
    }

    interface Vehicle

    @Serializable
    @SerialName("car")
    @Suppress("unused") // it is used to generate schema
    class Car(val seats: Int) : Vehicle

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Garage(val vehicle: Vehicle)

    @Test
    fun `should generate the subclasses registered in the serializers module`() {
        // given
        val generator = JsonSchemaGenerator {
            serializersModule = SerializersModule {
                polymorphic(Vehicle::class) {
                    subclass(Car::class)
                }
            }
        }

        // when
        val schema = generator.schemaOf<Garage>()

        // then
        schema sameAsSchema $$"""
            {
              "type": "object",
              "properties": {
                "vehicle": {
                  "$ref": "#/definitions/Vehicle"
                }
              },
              "required": ["vehicle"],
              "definitions": {
                "Vehicle": {
                  "type": "object",
                  "oneOf": [
                    {
                      "type": "object",
                      "properties": {
                        "type": {
                          "const": "car"
                        },
                        "seats": {
                          "type": "integer"
                        }
                      },
                      "required": ["type", "seats"]
                    }
                  ]
                }
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should fail when no subclasses are registered`() {
        assertFailsWith<IllegalArgumentException> {
            jsonSchemaOf<Garage>()
        }.message should {
            assert(startsWith("No subclasses of "))
            assert(endsWith(" are registered in the serializersModule, at $.vehicle"))
        }
    }

    @Serializable
    sealed interface Pointer {

        @Serializable
        @SerialName("mouse")
        @Suppress("unused") // it is used to generate schema
        class Mouse(val buttons: Int) : Pointer

    }

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Desk(val pointer: Pointer?)

    @Test
    fun `should admit null among the subclasses of an inlined nullable sealed class`() {
        // given
        val generator = JsonSchemaGenerator { inlineRefs = true }

        // when
        val schema = generator.schemaOf<Desk>()

        // then
        schema sameAsSchema """
            {
              "type": "object",
              "properties": {
                "pointer": {
                  "type": ["object", "null"],
                  "oneOf": [
                    {
                      "type": "object",
                      "properties": {
                        "type": {
                          "const": "mouse"
                        },
                        "buttons": {
                          "type": "integer"
                        }
                      },
                      "required": ["type", "buttons"]
                    },
                    {
                      "type": "null"
                    }
                  ]
                }
              },
              "required": ["pointer"]
            }
        """.trimIndent()
    }

}
