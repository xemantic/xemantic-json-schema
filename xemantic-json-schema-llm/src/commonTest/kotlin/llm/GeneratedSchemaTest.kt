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


package com.xemantic.json.schema.llm

import com.xemantic.json.schema.Schema
import com.xemantic.json.schema.JsonSchema
import com.xemantic.json.schema.annotation.Description
import com.xemantic.json.schema.annotation.Examples
import com.xemantic.json.schema.annotation.KeyPattern
import com.xemantic.json.schema.annotation.SchemaDeprecated
import com.xemantic.json.schema.annotation.Min
import com.xemantic.json.schema.annotation.Pattern
import com.xemantic.json.schema.generator.jsonSchemaOf
import com.xemantic.kotlin.test.assert
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.should
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.test.Test

/**
 * Adapts what the generator really produces, so that a change of the generator shows here.
 */
class GeneratedSchemaTest {

    @Serializable
    @Suppress("unused") // it is used to generate schema
    enum class Cabin { ECONOMY, BUSINESS }

    @Serializable
    @SerialName("Budget")
    @Suppress("unused") // it is used to generate schema
    class Budget(val amount: UInt, val currency: String = "EUR")

    @Serializable
    @SerialName("Trip")
    sealed interface Trip {

        @Serializable
        @SerialName("one-way")
        @Suppress("unused") // it is used to generate schema
        class OneWay(val date: String) : Trip

        @Serializable
        @SerialName("return")
        @Suppress("unused") // it is used to generate schema
        class Return(val outbound: String, val inbound: String) : Trip

    }

    @Serializable
    @Description("Searches flights")
    @Suppress("unused") // it is used to generate schema
    class SearchFlights(
        @Description("IATA code")
        @Pattern("^[A-Z]{3}$")
        val destination: String,
        val trip: Trip,
        @Min("1")
        val passengers: Int = 1,
        val cabin: Cabin?,
        val budget: Budget? = null
    )

    private val generated = jsonSchemaOf<SearchFlights>()

    @Test
    fun `should adapt a generated schema to OpenAI strict mode`() {
        // when
        val adapted = generated.adaptedTo(ToolSchemaProfile.OPENAI_STRICT)

        // then
        adapted sameAsSchema $$"""
            {
              "type": "object",
              "description": "Searches flights",
              "properties": {
                "destination": {"type": "string", "description": "IATA code", "pattern": "^[A-Z]{3}$"},
                "trip": {"$ref": "#/$defs/Trip"},
                "passengers": {"type": ["integer", "null"], "minimum": 1},
                "cabin": {"type": ["string", "null"], "enum": ["ECONOMY", "BUSINESS", null]},
                "budget": {
                  "anyOf": [
                    {"$ref": "#/$defs/Budget"},
                    {"type": "null"}
                  ]
                }
              },
              "required": ["destination", "trip", "cabin", "passengers", "budget"],
              "additionalProperties": false,
              "$defs": {
                "Trip": {
                  "anyOf": [
                    {
                      "type": "object",
                      "properties": {"type": {"const": "one-way"}, "date": {"type": "string"}},
                      "required": ["type", "date"],
                      "additionalProperties": false
                    },
                    {
                      "type": "object",
                      "properties": {
                        "type": {"const": "return"},
                        "outbound": {"type": "string"},
                        "inbound": {"type": "string"}
                      },
                      "required": ["type", "outbound", "inbound"],
                      "additionalProperties": false
                    }
                  ]
                },
                "Budget": {
                  "type": "object",
                  "properties": {
                    "amount": {"type": "integer", "minimum": 0},
                    "currency": {"type": ["string", "null"]}
                  },
                  "required": ["amount", "currency"],
                  "additionalProperties": false
                }
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should adapt a generated schema to the Schema Object of the Gemini API`() {
        // when
        val adapted = generated.adaptedTo(ToolSchemaProfile.GEMINI_OPENAPI)

        // then
        adapted sameAsSchema """
            {
              "type": "object",
              "description": "Searches flights",
              "properties": {
                "destination": {"type": "string", "description": "IATA code", "pattern": "^[A-Z]{3}$"},
                "trip": {
                  "type": "object",
                  "anyOf": [
                    {
                      "type": "object",
                      "properties": {
                        "type": {"type": "string", "enum": ["one-way"]},
                        "date": {"type": "string"}
                      },
                      "required": ["type", "date"]
                    },
                    {
                      "type": "object",
                      "properties": {
                        "type": {"type": "string", "enum": ["return"]},
                        "outbound": {"type": "string"},
                        "inbound": {"type": "string"}
                      },
                      "required": ["type", "outbound", "inbound"]
                    }
                  ]
                },
                "passengers": {"type": "integer", "minimum": 1},
                "cabin": {"type": "string", "enum": ["ECONOMY", "BUSINESS"], "nullable": true},
                "budget": {
                  "type": "object",
                  "properties": {
                    "amount": {"type": "integer", "minimum": 0},
                    "currency": {"type": "string"}
                  },
                  "required": ["amount"],
                  "nullable": true
                }
              },
              "required": ["destination", "trip", "cabin"]
            }
        """.trimIndent()
    }

    @Test
    fun `should adapt a generated schema to every profile`() {
        // when
        val adapted = ToolSchemaProfile.BUILT_IN.associateWith { generated.adaptedTo(it) }

        // then
        adapted should {
            have(getValue(ToolSchemaProfile.PORTABLE).definitions == null)
            have(getValue(ToolSchemaProfile.CLAUDE_STRICT).definitions!!.keys == setOf("Trip", "Budget"))
            have(getValue(ToolSchemaProfile.CLAUDE_STRICT).additionalProperties == Schema.False)
        }
    }

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Annotated(
        @SchemaDeprecated
        @Examples("""{"amount": 100}""")
        val budget: Budget?,
        @Description("The budget of the return trip")
        val returnBudget: Budget
    )

    @Test
    fun `should adapt a generated schema with annotated references to the strict modes`() {
        // when
        val schema = jsonSchemaOf<Annotated>()
        val openAi = schema.adaptedTo(ToolSchemaProfile.OPENAI_STRICT)
        val claude = schema.adaptedTo(ToolSchemaProfile.CLAUDE_STRICT)

        // then
        openAi sameAsSchema $$"""
            {
              "type": "object",
              "properties": {
                "budget": {
                  "description": "examples: {\"amount\":100}, deprecated",
                  "anyOf": [{"$ref": "#/$defs/Budget"}, {"type": "null"}]
                },
                "returnBudget": {
                  "description": "The budget of the return trip",
                  "anyOf": [{"$ref": "#/$defs/Budget"}]
                }
              },
              "required": ["budget", "returnBudget"],
              "additionalProperties": false,
              "$defs": {
                "Budget": {
                  "type": "object",
                  "properties": {
                    "amount": {"type": "integer", "minimum": 0},
                    "currency": {"type": ["string", "null"]}
                  },
                  "required": ["amount", "currency"],
                  "additionalProperties": false
                }
              }
            }
        """.trimIndent()
        assert((claude.properties!!.getValue("budget") as JsonSchema).description == """examples: {"amount":100}, deprecated""")
    }

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Labelled(@KeyPattern("^[a-z]+$") val labels: Map<String, String>)

    @Test
    fun `should adapt a generated map with a key pattern to the portable profile`() {
        // when
        val adapted = jsonSchemaOf<Labelled>().adaptedTo(ToolSchemaProfile.PORTABLE)

        // then
        adapted sameAsSchema """
            {
              "type": "object",
              "properties": {
                "labels": {
                  "type": "object",
                  "description": "keys matching: ^[a-z]+$",
                  "additionalProperties": {"type": "string"}
                }
              },
              "required": ["labels"]
            }
        """.trimIndent()
    }

}
