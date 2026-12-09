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

import com.xemantic.json.schema.annotation.*
import com.xemantic.json.schema.test.BigDecimal
import com.xemantic.json.schema.test.Money
import com.xemantic.json.schema.copy
import com.xemantic.json.schema.test.sameAsSchema
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.test.Test
import kotlin.time.Instant

class JsonSchemaGeneratorTest {

    @Test
    fun `should generate Int schema`() {
        // when
        val schema = jsonSchemaOf<Int>()

        // then
        schema sameAsSchema """
            {
              "type": "integer"
            }
        """.trimIndent()
    }

    @Test
    fun `should generate Byte schema`() {
        // when
        val schema = jsonSchemaOf<Byte>()

        // then
        schema sameAsSchema """
            {
              "type": "integer"
            }
        """.trimIndent()
    }

    @Test
    fun `should generate Short schema`() {
        // when
        val schema = jsonSchemaOf<Short>()

        // then
        schema sameAsSchema """
            {
              "type": "integer"
            }
        """.trimIndent()
    }

    @Test
    fun `should generate Double schema`() {
        // when
        val schema = jsonSchemaOf<Double>()

        // then
        schema sameAsSchema """
            {
              "type": "number"
            }
        """.trimIndent()
    }

    @Test
    fun `should generate Float schema`() {
        // when
        val schema = jsonSchemaOf<Float>()

        // then
        schema sameAsSchema """
            {
              "type": "number"
            }
        """.trimIndent()
    }

    @Test
    fun `should generate Boolean schema`() {
        // when
        val schema = jsonSchemaOf<Boolean>()

        // then
        schema sameAsSchema """
            {
              "type": "boolean"
            }
        """.trimIndent()
    }

    @Test
    fun `should generate Char schema`() {
        // when
        val schema = jsonSchemaOf<Char>()

        // then
        schema sameAsSchema """
            {
              "type": "string",
              "minLength": 1,
              "maxLength": 1
            }
        """.trimIndent()
    }

    @Test
    fun `should generate String schema`() {
        // when
        val schema = jsonSchemaOf<String>()

        // then
        schema sameAsSchema """
            {
              "type": "string"
            }
        """.trimIndent()
    }

    @Test
    fun `should generate List of Ints schema`() {
        // when
        val schema = jsonSchemaOf<List<Int>>()

        // then
        schema sameAsSchema """
            {
              "type": "array",
              "items": {
                "type": "integer"
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should generate List of Bytes schema`() {
        // when
        val schema = jsonSchemaOf<List<Byte>>()

        // then
        schema sameAsSchema """
            {
              "type": "array",
              "items": {
                "type": "integer"
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should generate List of Shorts schema`() {
        // when
        val schema = jsonSchemaOf<List<Short>>()

        // then
        schema sameAsSchema """
            {
              "type": "array",
              "items": {
                "type": "integer"
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should generate List of Doubles schema`() {
        // when
        val schema = jsonSchemaOf<List<Double>>()

        // then
        schema sameAsSchema """
            {
              "type": "array",
              "items": {
                "type": "number"
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should generate List of Floats schema`() {
        // when
        val schema = jsonSchemaOf<List<Float>>()

        // then
        schema sameAsSchema """
            {
              "type": "array",
              "items": {
                "type": "number"
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should generate List of Booleans schema`() {
        // when
        val schema = jsonSchemaOf<List<Boolean>>()

        // then
        schema sameAsSchema """
            {
              "type": "array",
              "items": {
                "type": "boolean"
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should generate List of Chars schema`() {
        // when
        val schema = jsonSchemaOf<List<Char>>()

        // then
        schema sameAsSchema """
            {
              "type": "array",
              "items": {
                "type": "string",
                "minLength": 1,
                "maxLength": 1
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should generate List of Strings schema`() {
        // when
        val schema = jsonSchemaOf<List<String>>()

        // then
        schema sameAsSchema """
            {
              "type": "array",
              "items": {
                "type": "string"
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should generate List of Lists of Strings schema`() {
        // when
        val schema = jsonSchemaOf<List<List<String>>>()

        // then
        schema sameAsSchema """
            {
              "type": "array",
              "items": {
                "type": "array",
                "items": {
                  "type": "string"
                }
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should generate schema for a primitive type with title and description`() {
        // when
        val schema = jsonSchemaOf<String>().copy {
            title = "foo"
            description = "bar"
        }

        // then
        schema sameAsSchema """
            {
              "type": "string",
              "title": "foo",
              "description": "bar"
            }
        """.trimIndent()
    }

    /**
     * Address is our first class to test generation of JSON schema.
     *
     * Kotlin serialization allows us to access both - data of an object and metadata of a class.
     * We are using this information to generate JSON schema.
     * All the serialization descriptors are build in compile time, therefore no reflection
     * is needed to access the metadata. Thanks to this fact, it is supported in kotlin multiplatform
     * project, where reflection is generally not supported.
     */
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
        val countryCode: String
    )

    @Test
    fun `should generate Address schema`() {
        // when
        val schema = jsonSchemaOf<Address>()

        // then
        schema sameAsSchema """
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
                }
              },
              "required": [
                "street",
                "city",
                "postalCode",
                "countryCode"
              ]
            }
        """.trimIndent()
    }

    /**
     * The [Person] class adds the 2nd level data structure to JSON schema generation testing,
     * referencing the [Address] and the [Mentor].
     *
     * It contains all the possible annotations and also attributes of type [Instant], [Money] and [BigDecimal],
     * so we can test if generated JSON schema will contain proper `date-time` `type` and regex `pattern`
     * keywords.
     */
    @Serializable
    @Description("Personal data")
    data class Person(
        @Description("The official name")
        val name: String,
        val birthDate: Instant,
        @Format(Format.EMAIL)
        @MinLength(6)
        @MaxLength(100)
        val email: String? = null,
        @Description("Main address")
        val address: Address?,
        @Description("A list of hobbies of the person")
        @MinItems(0)
        @MaxItems(10)
        @Pattern("[a-z_]")
        @ItemTitle("A hobby item")
        @ItemDescription("A hobby must be a unique identifier consisting out of lower case letters and underscores")
        @UniqueItems
        val hobbies: List<String>? = null,
        val mentors: List<Mentor>? = null,
        val salary: Money,
        val tax: BigDecimal,
        val status: Status,
        @Encoding(Encoding.BASE64)
        @ContentMediaType("image/png")
        val avatar: String,
        @Min("0")
        @Max("1000")
        val tokens: Int,
        @Min("0", exclusive = true)
        @Max("100", exclusive = true)
        @MultipleOf("100")
        val karma: Int,
        @Min("0")
        @Max("100")
        @MultipleOf("1")
        val experience: Double,
        @Min("0", exclusive = true)
        @Max("1", exclusive = true)
        val factor: Double
    )

    @Title("Entry status")
    @Description("The enumeration of possible entry status states, e.g. 'verification-pending', 'verified'")
    @Suppress("unused") // it is used to generate schema
    enum class Status {
        @SerialName("verification-pending")
        VERIFICATION_PENDING,

        @SerialName("verified")
        VERIFIED
    }

    @Serializable
    @SerialName("mentor")
    data class Mentor(
        val id: String
    )

    @Test
    fun `should generate schema for Person`() {
        // when
        val schema = jsonSchemaOf<Person>()

        // then
        schema sameAsSchema $$"""
            {
              "type": "object",
              "description": "Personal data",
              "properties": {
                "name": {
                  "type": "string",
                  "description": "The official name"
                },
                "birthDate": {
                  "type": "string",
                  "format": "date-time"
                },
                "email": {
                  "type": ["string", "null"],
                  "minLength": 6,
                  "maxLength": 100,
                  "format": "email"
                },
                "address": {
                  "description": "Main address",
                  "anyOf": [
                    {
                      "$ref": "#/definitions/address"
                    },
                    {
                      "type": "null"
                    }
                  ]
                },
                "hobbies": {
                  "type": ["array", "null"],
                  "description": "A list of hobbies of the person",
                  "items": {
                    "type": "string",
                    "title": "A hobby item",
                    "description": "A hobby must be a unique identifier consisting out of lower case letters and underscores",
                    "pattern": "[a-z_]"
                  },
                  "minItems": 0,
                  "maxItems": 10,
                  "uniqueItems": true
                },
                "mentors": {
                  "type": ["array", "null"],
                  "items": {
                    "$ref": "#/definitions/mentor"
                  }
                },
                "salary": {
                  "type": "string",
                  "description": "A monetary amount",
                  "pattern": "^-?[0-9]+\\.[0-9]{2}?$"
                },
                "tax": {
                  "type": "string",
                  "pattern": "^-?\\d+(\\.\\d+)?$"
                },
                "status": {
                  "type": "string",
                  "title": "Entry status",
                  "description": "The enumeration of possible entry status states, e.g. 'verification-pending', 'verified'",
                  "enum": [
                    "verification-pending",
                    "verified"
                  ]
                },
                "avatar": {
                  "type": "string",
                  "contentEncoding": "base64",
                  "contentMediaType": "image/png"
                },
                "tokens": {
                  "type": "integer",
                  "minimum": 0,
                  "maximum": 1000
                },
                "karma": {
                  "type": "integer",
                  "multipleOf": 100,
                  "exclusiveMinimum": 0,
                  "exclusiveMaximum": 100
                },
                "experience": {
                  "type": "number",
                  "multipleOf": 1,
                  "minimum": 0,
                  "maximum": 100
                },
                "factor": {
                  "type": "number",
                  "exclusiveMinimum": 0,
                  "exclusiveMaximum": 1
                }
              },
              "required": [
                "name",
                "birthDate",
                "address",
                "salary",
                "tax",
                "status",
                "avatar",
                "tokens",
                "karma",
                "experience",
                "factor"
              ],
              "definitions": {
                "address": {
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
                    }
                  },
                  "required": [
                    "street",
                    "city",
                    "postalCode",
                    "countryCode"
                  ]
                },
                "mentor": {
                  "type": "object",
                  "properties": {
                    "id": {
                      "type": "string"
                    }
                  },
                  "required": [
                    "id"
                  ]
                }
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should generate schema for Person with inline refs`() {
        // when
        val schema = JsonSchemaGenerator { inlineRefs = true }.schemaOf<Person>()

        // then
        schema sameAsSchema $$"""
            {
              "type": "object",
              "description": "Personal data",
              "properties": {
                "name": {
                  "type": "string",
                  "description": "The official name"
                },
                "birthDate": {
                  "type": "string",
                  "format": "date-time"
                },
                "email": {
                  "type": ["string", "null"],
                  "minLength": 6,
                  "maxLength": 100,
                  "format": "email"
                },
                "address": {
                  "type": ["object", "null"],
                  "title": "The full address",
                  "description": "Main address",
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
                    }
                  },
                  "required": [
                    "street",
                    "city",
                    "postalCode",
                    "countryCode"
                  ]
                },
                "hobbies": {
                  "type": ["array", "null"],
                  "description": "A list of hobbies of the person",
                  "items": {
                    "type": "string",
                    "title": "A hobby item",
                    "description": "A hobby must be a unique identifier consisting out of lower case letters and underscores",
                    "pattern": "[a-z_]"
                  },
                  "minItems": 0,
                  "maxItems": 10,
                  "uniqueItems": true
                },
                "mentors": {
                  "type": ["array", "null"],
                  "items": {
                    "type": "object",
                    "properties": {
                      "id": {
                        "type": "string"
                      }
                    },
                    "required": [
                      "id"
                    ]
                  }
                },
                "salary": {
                  "type": "string",
                  "description": "A monetary amount",
                  "pattern": "^-?[0-9]+\\.[0-9]{2}?$"
                },
                "tax": {
                  "type": "string",
                  "pattern": "^-?\\d+(\\.\\d+)?$"
                },
                "status": {
                  "type": "string",
                  "title": "Entry status",
                  "description": "The enumeration of possible entry status states, e.g. 'verification-pending', 'verified'",
                  "enum": [
                    "verification-pending",
                    "verified"
                  ]
                },
                "avatar": {
                  "type": "string",
                  "contentEncoding": "base64",
                  "contentMediaType": "image/png"
                },
                "tokens": {
                  "type": "integer",
                  "minimum": 0,
                  "maximum": 1000
                },
                "karma": {
                  "type": "integer",
                  "multipleOf": 100,
                  "exclusiveMinimum": 0,
                  "exclusiveMaximum": 100
                },
                "experience": {
                  "type": "number",
                  "multipleOf": 1,
                  "minimum": 0,
                  "maximum": 100
                },
                "factor": {
                  "type": "number",
                  "exclusiveMinimum": 0,
                  "exclusiveMaximum": 1
                }
              },
              "required": [
                "name",
                "birthDate",
                "address",
                "salary",
                "tax",
                "status",
                "avatar",
                "tokens",
                "karma",
                "experience",
                "factor"
              ]
            }
        """.trimIndent()
    }

    @Serializable
    @SerialName("animal")
    @Description("Animal")
    sealed interface Animal

    @Serializable
    @SerialName("mammal")
    @Description("Mammal")
    sealed interface Mammal : Animal {
        val legs: Int
    }

    @Serializable
    @SerialName("cat")
    @Description("Cat")
    @Suppress("unused") // used by the generator in test
    data class Cat(
        @Description("Legs")
        override val legs: Int = 2,
        val name: String,
    ) : Mammal

    @Serializable
    @SerialName("dog")
    @Description("Dog")
    @Suppress("unused") // used by the generator in test
    data class Dog(
        @Description("Legs")
        override val legs: Int = 2,
        val name: String,
    ) : Mammal

    @Test
    fun `should generate schema for Animal list`() {
        // when
        val schema = jsonSchemaOf<List<Animal>>()

        // then
        schema sameAsSchema $$"""
            {
              "type": "array",
              "items": {
                "$ref": "#/definitions/animal"
              },
              "definitions": {
                "animal": {
                  "type": "object",
                  "description": "Animal",
                  "oneOf": [
                    {
                      "type": "object",
                      "description": "Cat",
                      "properties": {
                        "type": {
                          "const": "cat"
                        },
                        "legs": {
                          "type": "integer",
                          "description": "Legs"
                        },
                        "name": {
                          "type": "string"
                        }
                      },
                      "required": [
                        "type",
                        "name"
                      ]
                    },
                    {
                      "type": "object",
                      "description": "Dog",
                      "properties": {
                        "type": {
                          "const": "dog"
                        },
                        "legs": {
                          "type": "integer",
                          "description": "Legs"
                        },
                        "name": {
                          "type": "string"
                        }
                      },
                      "required": [
                        "type",
                        "name"
                      ]
                    }
                  ]
                }
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should generate schema for Animal list with inline refs`() {
        // when
        val schema = JsonSchemaGenerator { inlineRefs = true }.schemaOf<List<Animal>>()

        // then
        schema sameAsSchema $$"""
            {
              "type": "array",
              "items": {
                "type": "object",
                "description": "Animal",
                "oneOf": [
                  {
                    "type": "object",
                    "description": "Cat",
                    "properties": {
                      "type": {
                        "const": "cat"
                      },
                      "legs": {
                        "type": "integer",
                        "description": "Legs"
                      },
                      "name": {
                        "type": "string"
                      }
                    },
                    "required": [
                      "type",
                      "name"
                    ]
                  },
                  {
                    "type": "object",
                    "description": "Dog",
                    "properties": {
                      "type": {
                        "const": "dog"
                      },
                      "legs": {
                        "type": "integer",
                        "description": "Legs"
                      },
                      "name": {
                        "type": "string"
                      }
                    },
                    "required": [
                      "type",
                      "name"
                    ]
                  }
                ]
              }
            }
        """.trimIndent()
    }

    /**
     * Test class `Foo` containing monetary amounts.
     *
     * Note: Normally the [Title] and [Description] is already set on the [Money],
     * so we want to test if we can override it.
     */
    @Serializable
    @SerialName("foo")
    @Description("A container of monetary amounts")
    @Suppress("unused") // it is used to generate schema
    class Foo(
        @Title("Money 1, without property description")
        val money1: Money,
        @Title("Money 2, with property description")
        @Description("A monetary amount with property description")
        var money2: Money
    )

    @Test
    fun `should prioritize title and description set on property over the one set for the whole class`() {
        val schema = jsonSchemaOf<Foo>()

        // then
        schema sameAsSchema """
            {
              "type": "object",
              "description": "A container of monetary amounts",
              "properties": {
                "money1": {
                  "type": "string",
                  "title": "Money 1, without property description",
                  "description": "A monetary amount",
                  "pattern": "^-?[0-9]+\\.[0-9]{2}?$"
                },
                "money2": {
                  "type": "string",
                  "title": "Money 2, with property description",
                  "description": "A monetary amount with property description",
                  "pattern": "^-?[0-9]+\\.[0-9]{2}?$"
                }
              },
              "required": [
                "money1",
                "money2"
              ]
            }
        """.trimIndent()
    }

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Bar(val foo: Foo)

    /**
     * It seems that `additionalProperties: false` is preferred in the Open AI API documentation.
     */
    @Test
    fun `should output additionalProperties keyword`() {
        // when
        val schema = JsonSchemaGenerator { additionalProperties = false }.schemaOf<Bar>()

        // then
        schema sameAsSchema $$"""
            {
              "type": "object",
              "properties": {
                "foo": {
                  "$ref": "#/definitions/foo"
                }
              },
              "required": [
                "foo"
              ],
              "definitions": {
                "foo": {
                  "type": "object",
                  "description": "A container of monetary amounts",
                  "properties": {
                    "money1": {
                      "type": "string",
                      "title": "Money 1, without property description",
                      "description": "A monetary amount",
                      "pattern": "^-?[0-9]+\\.[0-9]{2}?$"
                    },
                    "money2": {
                      "type": "string",
                      "title": "Money 2, with property description",
                      "description": "A monetary amount with property description",
                      "pattern": "^-?[0-9]+\\.[0-9]{2}?$"
                    }
                  },
                  "required": [
                    "money1",
                    "money2"
                  ],
                  "additionalProperties": false
                }
              },
              "additionalProperties": false
            }
        """.trimIndent()
    }

    @Serializable
    @SerialName("node")
    @Suppress("unused") // used in serialization
    class Node(
        @Description("Value stored in the node")
        val value: Int,
        @Description("Left child node")
        val left: Node? = null,
        @Description("Right child node")
        val right: Node? = null
    )

    @Test
    fun `should generate schema of recursive structure`() {
        // when
        val schema = jsonSchemaOf<Node>()

        // then
        schema sameAsSchema $$"""
            {
              "type": "object",
              "properties": {
                "value": {
                  "type": "integer",
                  "description": "Value stored in the node"
                },
                "left": {
                  "description": "Left child node",
                  "anyOf": [
                    {
                      "$ref": "#"
                    },
                    {
                      "type": "null"
                    }
                  ]
                },
                "right": {
                  "description": "Right child node",
                  "anyOf": [
                    {
                      "$ref": "#"
                    },
                    {
                      "type": "null"
                    }
                  ]
                }
              },
              "required": [
                "value"
              ]
            }
        """.trimIndent()
    }

    @Test
    fun `should create schema of list of recursive structures`() {
        // when
        val schema = jsonSchemaOf<List<Node>>()

        // then
        schema sameAsSchema $$"""
            {
              "type": "array",
              "items": {
                "$ref": "#/definitions/node"
              },
              "definitions": {
                "node": {
                  "type": "object",
                  "properties": {
                    "value": {
                      "type": "integer",
                      "description": "Value stored in the node"
                    },
                    "left": {
                      "description": "Left child node",
                      "anyOf": [
                        {
                          "$ref": "#/definitions/node"
                        },
                        {
                          "type": "null"
                        }
                      ]
                    },
                    "right": {
                      "description": "Right child node",
                      "anyOf": [
                        {
                          "$ref": "#/definitions/node"
                        },
                        {
                          "type": "null"
                        }
                      ]
                    }
                  },
                  "required": [
                    "value"
                  ]
                }
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should override title and description of the class`() {
        // when
        val schema = jsonSchemaOf<Foo>().copy {
            title = "New title"
            description = "New description"
        }

        // then
        schema sameAsSchema """
            {
              "type": "object",
              "title": "New title",
              "description": "New description",
              "properties": {
                "money1": {
                  "type": "string",
                  "title": "Money 1, without property description",
                  "description": "A monetary amount",
                  "pattern": "^-?[0-9]+\\.[0-9]{2}?$"
                },
                "money2": {
                  "type": "string",
                  "title": "Money 2, with property description",
                  "description": "A monetary amount with property description",
                  "pattern": "^-?[0-9]+\\.[0-9]{2}?$"
                }
              },
              "required": [
                "money1",
                "money2"
              ]
            }
        """.trimIndent()
    }

}
