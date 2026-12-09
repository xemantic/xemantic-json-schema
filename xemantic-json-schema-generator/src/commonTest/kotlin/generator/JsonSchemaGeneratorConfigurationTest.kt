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

import com.xemantic.json.schema.SchemaFormat
import com.xemantic.json.schema.test.sameAsSchema
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.should
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import kotlin.test.Test
import kotlin.time.Duration

class JsonSchemaGeneratorConfigurationTest {

    @Serializable(LinkSerializer::class)
    class Link(val url: String)

    object LinkSerializer : KSerializer<Link> {
        override val descriptor = PrimitiveSerialDescriptor("com.example.Link", PrimitiveKind.STRING)
        override fun serialize(encoder: Encoder, value: Link) = encoder.encodeString(value.url)
        override fun deserialize(decoder: Decoder) = Link(decoder.decodeString())
    }

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Page(val links: List<Link>)

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Site(val home: Page)

    @Test
    fun `should define schemas in defs and name them and their formats as configured`() {
        // given
        val base = JsonSchemaGenerator {
            dialect = JsonSchemaDialect.DRAFT_2020_12
            definitionName = { it.substringAfterLast('.') }
        }
        val generator = JsonSchemaGenerator(from = base) {
            formats = mapOf("com.example.Link" to SchemaFormat.Uri)
            additionalProperties = false
        }

        // when
        val schema = generator.schemaOf<Site>()

        // then
        schema sameAsSchema $$"""
            {
              "type": "object",
              "properties": {
                "home": {
                  "$ref": "#/$defs/Page"
                }
              },
              "required": ["home"],
              "additionalProperties": false,
              "$defs": {
                "Page": {
                  "type": "object",
                  "properties": {
                    "links": {
                      "type": "array",
                      "items": {
                        "type": "string",
                        "format": "uri"
                      }
                    }
                  },
                  "required": ["links"],
                  "additionalProperties": false
                }
              }
            }
        """.trimIndent()
    }

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Visit(val link: Link, val duration: Duration)

    @Test
    fun `should add the configured formats to the ones of the known types`() {
        // given
        val generator = JsonSchemaGenerator {
            formats = mapOf("com.example.Link" to SchemaFormat.Uri)
        }

        // when
        val schema = generator.schemaOf<Visit>()

        // then
        schema sameAsSchema """
            {
              "type": "object",
              "properties": {
                "link": {
                  "type": "string",
                  "format": "uri"
                },
                "duration": {
                  "type": "string",
                  "format": "duration"
                }
              },
              "required": ["link", "duration"]
            }
        """.trimIndent()
    }

    @Test
    fun `should prefer a configured format over the one of a known type`() {
        // given
        val generator = JsonSchemaGenerator {
            formats = mapOf("kotlin.time.Duration" to SchemaFormat.of("iso-duration"))
        }

        // when
        val schema = generator.schemaOf<Duration>()

        // then
        schema sameAsSchema """
            {
              "type": "string",
              "format": "iso-duration"
            }
        """.trimIndent()
    }

    interface Pet

    @Serializable
    @SerialName("dog")
    @Suppress("unused") // it is used to generate schema
    class Dog(val name: String, val nickname: String?) : Pet

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Owner(val pet: Pet)

    @Test
    fun `should take explicitNulls and classDiscriminator and serializersModule from Json`() {
        // given
        val json = Json {
            explicitNulls = false
            classDiscriminator = "kind"
            serializersModule = SerializersModule {
                polymorphic(Pet::class) {
                    subclass(Dog::class)
                }
            }
        }

        // when
        val schema = JsonSchemaGenerator(json).schemaOf<Owner>()

        // then
        schema sameAsSchema $$"""
            {
              "type": "object",
              "properties": {
                "pet": {
                  "$ref": "#/definitions/Pet"
                }
              },
              "required": ["pet"],
              "definitions": {
                "Pet": {
                  "type": "object",
                  "oneOf": [
                    {
                      "type": "object",
                      "properties": {
                        "kind": {
                          "const": "dog"
                        },
                        "name": {
                          "type": "string"
                        },
                        "nickname": {
                          "type": "string"
                        }
                      },
                      "required": ["kind", "name"]
                    }
                  ]
                }
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should configure a generator created from Json`() {
        // given
        val json = Json { explicitNulls = false }
        val base = JsonSchemaGenerator { additionalProperties = false }

        // when
        val generator = JsonSchemaGenerator(json, from = base) {
            dialect = JsonSchemaDialect.DRAFT_2020_12
        }

        // then
        generator.configuration should {
            have(!explicitNulls)
            have(additionalProperties == false)
            have(dialect == JsonSchemaDialect.DRAFT_2020_12)
        }

    }

    @Serializable
    @Suppress("unused") // it is used to generate schema
    enum class AccountKind { PERSONAL_ACCOUNT }

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Account(
        val accountId: String,
        @SerialName("ownerName") val owner: String,
        val accountKind: AccountKind,
        val creditLimit: Int = 0
    )

    @Test
    fun `should name the properties with the naming strategy of Json`() {
        // given
        val json = Json {
            namingStrategy = JsonNamingStrategy.SnakeCase
        }

        // when
        val schema = JsonSchemaGenerator(json).schemaOf<Account>()

        // then
        schema sameAsSchema """
            {
              "type": "object",
              "properties": {
                "account_id": {
                  "type": "string"
                },
                "owner_name": {
                  "type": "string"
                },
                "account_kind": {
                  "type": "string",
                  "enum": ["PERSONAL_ACCOUNT"]
                },
                "credit_limit": {
                  "type": "integer"
                }
              },
              "required": ["account_id", "owner_name", "account_kind"]
            }
        """.trimIndent()
    }

    @Test
    fun `should decode with the naming strategy what the schema describes`() {
        // given
        val json = Json {
            namingStrategy = JsonNamingStrategy.SnakeCase
        }

        // when
        val account = json.decodeFromString<Account>(
            """{"account_id":"a1","owner_name":"Ada","account_kind":"PERSONAL_ACCOUNT","credit_limit":5}"""
        )

        // then
        account should {
            have(accountId == "a1")
            have(owner == "Ada")
            have(creditLimit == 5)
        }
    }

}
