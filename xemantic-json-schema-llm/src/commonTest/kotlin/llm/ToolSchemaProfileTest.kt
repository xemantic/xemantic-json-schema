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

import com.xemantic.json.schema.JsonSchema
import com.xemantic.json.schema.JsonType
import com.xemantic.kotlin.test.assert
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.should
import kotlin.test.Test
import kotlin.test.assertFailsWith

class ToolSchemaProfileTest {

    /** What the generator produces for a class with constraints, an optional reference, and a nullable property. */
    private val bookFlight = schema($$"""
        {
          "type": "object",
          "description": "Books a flight",
          "properties": {
            "destination": {"type": "string", "minLength": 3, "description": "IATA code"},
            "passengers": {"type": "integer", "minimum": 1, "maximum": 9},
            "seat": {"$ref": "#/definitions/Seat", "description": "The preferred seat"},
            "notes": {"type": ["string", "null"]},
            "website": {"type": "string", "format": "uri"},
            "tags": {"type": "array", "items": {"type": "string"}, "minItems": 2, "uniqueItems": true}
          },
          "required": ["destination", "passengers", "notes"],
          "definitions": {
            "Seat": {
              "type": "object",
              "properties": {
                "row": {"type": "integer"},
                "letter": {"type": "string", "enum": ["A", "B"]}
              },
              "required": ["row"]
            }
          }
        }
    """.trimIndent())

    /** What the generator produces for a property of a sealed class. */
    private val draw = schema($$"""
        {
          "type": "object",
          "properties": {
            "shape": {"$ref": "#/definitions/Shape"}
          },
          "required": ["shape"],
          "definitions": {
            "Shape": {
              "type": "object",
              "oneOf": [
                {
                  "type": "object",
                  "properties": {"type": {"const": "circle"}, "radius": {"type": "number"}},
                  "required": ["type", "radius"]
                },
                {
                  "type": "object",
                  "properties": {"type": {"const": "square"}, "side": {"type": "number"}},
                  "required": ["type", "side"]
                }
              ]
            }
          }
        }
    """.trimIndent())

    private val linkedList = schema($$"""
        {
          "type": "object",
          "properties": {
            "value": {"type": "string"},
            "next": {"$ref": "#"}
          },
          "required": ["value"]
        }
    """.trimIndent())

    private val dictionary = schema("""
        {
          "type": "object",
          "properties": {
            "entries": {"type": "object", "additionalProperties": {"type": "string"}}
          },
          "required": ["entries"]
        }
    """.trimIndent())

    // PORTABLE

    @Test
    fun `should inline references and describe constraints for the portable profile`() {
        // when
        val adapted = bookFlight.adaptedTo(ToolSchemaProfile.PORTABLE)

        // then
        adapted sameAsSchema """
            {
              "type": "object",
              "description": "Books a flight",
              "properties": {
                "destination": {"type": "string", "description": "IATA code (minimum length: 3)"},
                "passengers": {"type": "integer", "description": "minimum: 1, maximum: 9"},
                "seat": {
                  "type": "object",
                  "description": "The preferred seat",
                  "properties": {
                    "row": {"type": "integer"},
                    "letter": {"type": "string", "enum": ["A", "B"]}
                  },
                  "required": ["row"]
                },
                "notes": {"type": ["string", "null"]},
                "website": {"type": "string", "format": "uri"},
                "tags": {
                  "type": "array",
                  "items": {"type": "string"},
                  "description": "minimum items: 2, unique items"
                }
              },
              "required": ["destination", "passengers", "notes"]
            }
        """.trimIndent()
    }

    @Test
    fun `should say oneOf as anyOf for the portable profile`() {
        // when
        val adapted = draw.adaptedTo(ToolSchemaProfile.PORTABLE)

        // then
        adapted sameAsSchema """
            {
              "type": "object",
              "properties": {
                "shape": {
                  "type": "object",
                  "anyOf": [
                    {
                      "type": "object",
                      "properties": {"type": {"const": "circle"}, "radius": {"type": "number"}},
                      "required": ["type", "radius"]
                    },
                    {
                      "type": "object",
                      "properties": {"type": {"const": "square"}, "side": {"type": "number"}},
                      "required": ["type", "side"]
                    }
                  ]
                }
              },
              "required": ["shape"]
            }
        """.trimIndent()
    }

    @Test
    fun `should keep a map for the portable profile`() {
        // when
        val adapted = dictionary.adaptedTo(ToolSchemaProfile.PORTABLE)

        // then
        assert(adapted == dictionary)
    }

    @Test
    fun `should fail to inline a schema referring to itself`() {
        assertFailsWith<IllegalArgumentException> {
            // when
            linkedList.adaptedTo(ToolSchemaProfile.PORTABLE)
        } should {
            have(message == "A schema referring to itself ('#') cannot be repeated in place, at #/properties/next")
        }
    }

    @Test
    fun `should fail to inline a reference to another document`() {
        // given
        val external = schema($$"""{"type": "object", "properties": {"a": {"$ref": "https://example.com/a.json"}}}""")

        assertFailsWith<IllegalArgumentException> {
            // when
            external.adaptedTo(ToolSchemaProfile.PORTABLE)
        } should {
            have(message == "The reference 'https://example.com/a.json' is not one to a definition of the root schema, " +
                    "at #/properties/a")
        }
    }

    // OPENAI_STRICT

    @Test
    fun `should require every property and close every object for OpenAI strict mode`() {
        // when
        val adapted = bookFlight.adaptedTo(ToolSchemaProfile.OPENAI_STRICT)

        // then
        adapted sameAsSchema $$"""
            {
              "type": "object",
              "description": "Books a flight",
              "properties": {
                "destination": {"type": "string", "description": "IATA code (minimum length: 3)"},
                "passengers": {"type": "integer", "minimum": 1, "maximum": 9},
                "seat": {
                  "description": "The preferred seat",
                  "anyOf": [
                    {"$ref": "#/$defs/Seat"},
                    {"type": "null"}
                  ]
                },
                "notes": {"type": ["string", "null"]},
                "website": {"type": ["string", "null"], "description": "format: uri"},
                "tags": {
                  "type": ["array", "null"],
                  "items": {"type": "string"},
                  "minItems": 2,
                  "description": "unique items"
                }
              },
              "required": ["destination", "passengers", "notes", "seat", "website", "tags"],
              "additionalProperties": false,
              "$defs": {
                "Seat": {
                  "type": "object",
                  "properties": {
                    "row": {"type": "integer"},
                    "letter": {
                      "anyOf": [
                        {"type": "string", "enum": ["A", "B"]},
                        {"type": "null"}
                      ]
                    }
                  },
                  "required": ["row", "letter"],
                  "additionalProperties": false
                }
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should keep a schema referring to itself for OpenAI strict mode`() {
        // when
        val adapted = linkedList.adaptedTo(ToolSchemaProfile.OPENAI_STRICT)

        // then
        adapted sameAsSchema $$"""
            {
              "type": "object",
              "properties": {
                "value": {"type": "string"},
                "next": {
                  "anyOf": [
                    {"$ref": "#"},
                    {"type": "null"}
                  ]
                }
              },
              "required": ["value", "next"],
              "additionalProperties": false
            }
        """.trimIndent()
    }

    @Test
    fun `should describe the default value for OpenAI strict mode`() {
        // given
        val search = schema("""
            {
              "type": "object",
              "properties": {
                "limit": {"type": "integer", "default": 10, "description": "Page size"}
              }
            }
        """.trimIndent())

        // when
        val adapted = search.adaptedTo(ToolSchemaProfile.OPENAI_STRICT)

        // then
        adapted sameAsSchema """
            {
              "type": "object",
              "properties": {
                "limit": {"type": ["integer", "null"], "description": "Page size (default: 10)"}
              },
              "required": ["limit"],
              "additionalProperties": false
            }
        """.trimIndent()
    }

    @Test
    fun `should fail to adapt a map for a strict mode`() {
        assertFailsWith<IllegalArgumentException> {
            // when
            dictionary.adaptedTo(ToolSchemaProfile.OPENAI_STRICT)
        } should {
            have(message == "A map (additionalProperties with a schema) is not accepted: " +
                    "use a list of key and value entries, at #/properties/entries")
        }

        assertFailsWith<IllegalArgumentException> {
            // when
            dictionary.adaptedTo(ToolSchemaProfile.CLAUDE_STRICT)
        } should {
            have(message == "A map (additionalProperties with a schema) is not accepted: " +
                    "use a list of key and value entries, at #/properties/entries")
        }
    }

    @Test
    fun `should fail to adapt a root union for a strict mode`() {
        // given
        val union = schema("""
            {
              "type": "object",
              "oneOf": [
                {"type": "object", "properties": {"a": {"type": "string"}}},
                {"type": "object", "properties": {"b": {"type": "string"}}}
              ]
            }
        """.trimIndent())

        assertFailsWith<IllegalArgumentException> {
            // when
            union.adaptedTo(ToolSchemaProfile.OPENAI_STRICT)
        } should {
            have(message == "The schema of the input of a tool cannot be a union: make it a property of a class, at #")
        }
    }

    // CLAUDE_STRICT

    @Test
    fun `should describe the constraints the Claude API rejects`() {
        // when
        val adapted = bookFlight.adaptedTo(ToolSchemaProfile.CLAUDE_STRICT)

        // then
        adapted sameAsSchema $$"""
            {
              "type": "object",
              "description": "Books a flight",
              "properties": {
                "destination": {"type": "string", "description": "IATA code (minimum length: 3)"},
                "passengers": {"type": "integer", "description": "minimum: 1, maximum: 9"},
                "seat": {"$ref": "#/definitions/Seat", "description": "The preferred seat"},
                "notes": {"type": ["string", "null"]},
                "website": {"type": "string", "format": "uri"},
                "tags": {
                  "type": "array",
                  "items": {"type": "string"},
                  "description": "minimum items: 2, unique items"
                }
              },
              "required": ["destination", "passengers", "notes"],
              "additionalProperties": false,
              "definitions": {
                "Seat": {
                  "type": "object",
                  "properties": {
                    "row": {"type": "integer"},
                    "letter": {"type": "string", "enum": ["A", "B"]}
                  },
                  "required": ["row"],
                  "additionalProperties": false
                }
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should keep minItems of one for Claude strict tool use`() {
        // given
        val nonEmpty = schema("""
            {
              "type": "object",
              "properties": {
                "ids": {"type": "array", "items": {"type": "integer"}, "minItems": 1}
              },
              "required": ["ids"]
            }
        """.trimIndent())

        // when
        val adapted = nonEmpty.adaptedTo(ToolSchemaProfile.CLAUDE_STRICT)

        // then
        adapted sameAsSchema """
            {
              "type": "object",
              "properties": {
                "ids": {"type": "array", "items": {"type": "integer"}, "minItems": 1}
              },
              "required": ["ids"],
              "additionalProperties": false
            }
        """.trimIndent()
    }

    @Test
    fun `should say a sealed class as anyOf alone for Claude strict tool use`() {
        // when
        val adapted = draw.adaptedTo(ToolSchemaProfile.CLAUDE_STRICT)

        // then
        adapted sameAsSchema $$"""
            {
              "type": "object",
              "properties": {
                "shape": {"$ref": "#/definitions/Shape"}
              },
              "required": ["shape"],
              "additionalProperties": false,
              "definitions": {
                "Shape": {
                  "anyOf": [
                    {
                      "type": "object",
                      "properties": {"type": {"const": "circle"}, "radius": {"type": "number"}},
                      "required": ["type", "radius"],
                      "additionalProperties": false
                    },
                    {
                      "type": "object",
                      "properties": {"type": {"const": "square"}, "side": {"type": "number"}},
                      "required": ["type", "side"],
                      "additionalProperties": false
                    }
                  ]
                }
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should fail to adapt a schema referring to itself for Claude strict tool use`() {
        assertFailsWith<IllegalArgumentException> {
            // when
            linkedList.adaptedTo(ToolSchemaProfile.CLAUDE_STRICT)
        } should {
            have(message == "A schema referring to itself ('#') is not accepted, at #")
        }
    }

    @Test
    fun `should fail to adapt schemas referring to each other for Claude strict tool use`() {
        // given
        val mutual = schema($$"""
            {
              "type": "object",
              "properties": {"a": {"$ref": "#/$defs/A"}},
              "$defs": {
                "A": {"type": "object", "properties": {"b": {"$ref": "#/$defs/B"}}},
                "B": {"type": "object", "properties": {"a": {"$ref": "#/$defs/A"}}}
              }
            }
        """.trimIndent())

        assertFailsWith<IllegalArgumentException> {
            // when
            mutual.adaptedTo(ToolSchemaProfile.CLAUDE_STRICT)
        } should {
            have(message == $$"A schema referring to itself ('#/$defs/A') is not accepted, at #")
        }
    }

    @Test
    fun `should fail to adapt more optional properties than Claude strict tool use accepts`() {
        // given
        val wide = JsonSchema(JsonType.Object) {
            properties = (1..25).associate { "p$it" to JsonSchema(JsonType.String) }
        }

        assertFailsWith<IllegalArgumentException> {
            // when
            wide.adaptedTo(ToolSchemaProfile.CLAUDE_STRICT)
        } should {
            have(message == "25 optional properties, while at most 24 are accepted, at #")
        }
    }

    @Test
    fun `should fail to adapt more union types than Claude strict tool use accepts`() {
        // given
        val names = (1..17).map { "p$it" }
        val wide = JsonSchema(JsonType.Object) {
            properties = names.associateWith { JsonSchema(JsonType.String, JsonType.Null) }
            required = names
        }

        assertFailsWith<IllegalArgumentException> {
            // when
            wide.adaptedTo(ToolSchemaProfile.CLAUDE_STRICT)
        } should {
            have(message == "17 schemas of a union type, while at most 16 are accepted, at #")
        }
    }

    // GEMINI_OPENAPI

    @Test
    fun `should adapt to the Schema Object of the Gemini API`() {
        // when
        val adapted = bookFlight.adaptedTo(ToolSchemaProfile.GEMINI_OPENAPI)

        // then
        adapted sameAsSchema """
            {
              "type": "object",
              "description": "Books a flight",
              "properties": {
                "destination": {"type": "string", "minLength": 3, "description": "IATA code"},
                "passengers": {"type": "integer", "minimum": 1, "maximum": 9},
                "seat": {
                  "type": "object",
                  "description": "The preferred seat",
                  "properties": {
                    "row": {"type": "integer"},
                    "letter": {"type": "string", "enum": ["A", "B"]}
                  },
                  "required": ["row"]
                },
                "notes": {"type": "string", "nullable": true},
                "website": {"type": "string", "format": "uri"},
                "tags": {
                  "type": "array",
                  "items": {"type": "string"},
                  "minItems": 2,
                  "description": "unique items"
                }
              },
              "required": ["destination", "passengers", "notes"]
            }
        """.trimIndent()
    }

    @Test
    fun `should say const as enum and a nullable reference as nullable for the Gemini API`() {
        // given
        val schema = schema($$"""
            {
              "type": "object",
              "properties": {
                "kind": {"const": "circle"},
                "version": {"const": 2},
                "codes": {"enum": [1, 2]},
                "seat": {
                  "description": "The seat",
                  "anyOf": [
                    {"$ref": "#/definitions/Seat"},
                    {"type": "null"}
                  ]
                }
              },
              "additionalProperties": false,
              "definitions": {
                "Seat": {"type": "object", "properties": {"row": {"type": "integer"}}, "additionalProperties": false}
              }
            }
        """.trimIndent())

        // when
        val adapted = schema.adaptedTo(ToolSchemaProfile.GEMINI_OPENAPI)

        // then
        adapted sameAsSchema """
            {
              "type": "object",
              "properties": {
                "kind": {"type": "string", "enum": ["circle"]},
                "version": {"type": "number", "description": "constant: 2"},
                "codes": {"description": "one of: 1, 2"},
                "seat": {
                  "type": "object",
                  "description": "The seat",
                  "properties": {"row": {"type": "integer"}},
                  "nullable": true
                }
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should fail to adapt a map for the Gemini API`() {
        assertFailsWith<IllegalArgumentException> {
            // when
            dictionary.adaptedTo(ToolSchemaProfile.GEMINI_OPENAPI)
        } should {
            have(message == "A map (additionalProperties with a schema) is not accepted: " +
                    "use a list of key and value entries, at #/properties/entries")
        }
    }

    @Test
    fun `should adapt a nullable reference next to the annotations a strict mode describes`() {
        // given
        val schema = schema($$"""
            {
              "type": "object",
              "properties": {
                "seat": {
                  "deprecated": true,
                  "examples": [{"row": 1}],
                  "anyOf": [{"$ref": "#/definitions/Seat"}, {"type": "null"}]
                }
              },
              "required": ["seat"],
              "definitions": {
                "Seat": {"type": "object", "properties": {"row": {"type": "integer"}}, "required": ["row"]}
              }
            }
        """.trimIndent())

        // when
        val adapted = schema.adaptedTo(ToolSchemaProfile.CLAUDE_STRICT)

        // then
        adapted sameAsSchema $$"""
            {
              "type": "object",
              "properties": {
                "seat": {
                  "description": "examples: {\"row\":1}, deprecated",
                  "anyOf": [{"$ref": "#/definitions/Seat"}, {"type": "null"}]
                }
              },
              "required": ["seat"],
              "additionalProperties": false,
              "definitions": {
                "Seat": {
                  "type": "object",
                  "properties": {"row": {"type": "integer"}},
                  "required": ["row"],
                  "additionalProperties": false
                }
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should say a reference next to annotations as anyOf for OpenAI strict mode`() {
        // given
        val schema = schema($$"""
            {
              "type": "object",
              "properties": {
                "seat": {"$ref": "#/definitions/Seat", "description": "The preferred seat"},
                "spare": {"$ref": "#/definitions/Seat"}
              },
              "required": ["seat", "spare"],
              "definitions": {
                "Seat": {"type": "object", "properties": {"row": {"type": "integer"}}, "required": ["row"]}
              }
            }
        """.trimIndent())

        // when
        val adapted = schema.adaptedTo(ToolSchemaProfile.OPENAI_STRICT)

        // then
        adapted sameAsSchema $$"""
            {
              "type": "object",
              "properties": {
                "seat": {
                  "description": "The preferred seat",
                  "anyOf": [{"$ref": "#/$defs/Seat"}]
                },
                "spare": {"$ref": "#/$defs/Seat"}
              },
              "required": ["seat", "spare"],
              "additionalProperties": false,
              "$defs": {
                "Seat": {
                  "type": "object",
                  "properties": {"row": {"type": "integer"}},
                  "required": ["row"],
                  "additionalProperties": false
                }
              }
            }
        """.trimIndent()
    }

    @Test
    fun `should say a reference to the schema itself next to annotations as anyOf for OpenAI strict mode`() {
        // given
        val tree = schema($$"""
            {
              "type": "object",
              "properties": {
                "children": {"type": "array", "items": {"$ref": "#", "description": "A child"}}
              },
              "required": ["children"]
            }
        """.trimIndent())

        // when
        val adapted = tree.adaptedTo(ToolSchemaProfile.OPENAI_STRICT)

        // then
        adapted sameAsSchema $$"""
            {
              "type": "object",
              "properties": {
                "children": {
                  "type": "array",
                  "items": {"description": "A child", "anyOf": [{"$ref": "#"}]}
                }
              },
              "required": ["children"],
              "additionalProperties": false
            }
        """.trimIndent()
    }

    @Test
    fun `should describe the keys of a map for the portable profile`() {
        // given
        val labels = schema("""
            {
              "type": "object",
              "properties": {
                "labels": {
                  "type": "object",
                  "description": "The labels",
                  "propertyNames": {"pattern": "^[a-z]+$"},
                  "additionalProperties": {"type": "string"}
                },
                "byColor": {
                  "type": "object",
                  "propertyNames": {"enum": ["RED", "GREEN"]},
                  "additionalProperties": {"type": "integer"}
                }
              }
            }
        """.trimIndent())

        // when
        val adapted = labels.adaptedTo(ToolSchemaProfile.PORTABLE)

        // then
        adapted sameAsSchema """
            {
              "type": "object",
              "properties": {
                "labels": {
                  "type": "object",
                  "description": "The labels (keys matching: ^[a-z]+$)",
                  "additionalProperties": {"type": "string"}
                },
                "byColor": {
                  "type": "object",
                  "description": "keys one of: RED, GREEN",
                  "additionalProperties": {"type": "integer"}
                }
              }
            }
        """.trimIndent()
    }

    // every profile

    @Test
    fun `should fail to adapt a schema which is not an object`() {
        // given
        val text = JsonSchema(JsonType.String)

        ToolSchemaProfile.BUILT_IN.forEach { profile ->
            assertFailsWith<IllegalArgumentException> {
                // when
                text.adaptedTo(profile)
            } should {
                have(message == "The schema of the input of a tool must be of the object type, at #")
            }
        }
    }

    @Test
    fun `should fail to adapt the keywords a strict or an OpenAPI profile does not accept`() {
        // given
        val conditional = schema("""
            {
              "type": "object",
              "properties": {
                "a": {"not": {"type": "string"}, "if": {"type": "integer"}}
              }
            }
        """.trimIndent())

        (ToolSchemaProfile.BUILT_IN - ToolSchemaProfile.PORTABLE).forEach { profile ->
            assertFailsWith<IllegalArgumentException> {
                // when
                conditional.adaptedTo(profile)
            } should {
                have(message == "The keywords [not, if] are not accepted, at #/properties/a")
            }
        }
    }

    @Test
    fun `should keep the keywords an API which is not strict ignores for the portable profile`() {
        // given
        val conditional = schema("""
            {
              "type": "object",
              "properties": {
                "a": {"not": {"type": "string"}, "if": {"type": "integer"}},
                "b": {"type": "array", "prefixItems": [{"type": "string"}]},
                "c": {"type": "object", "patternProperties": {"^x-": {"type": "string"}}, "propertyNames": {"format": "email"}},
                "d": {"allOf": [{"type": "string"}]}
              }
            }
        """.trimIndent())

        // when
        val adapted = conditional.adaptedTo(ToolSchemaProfile.PORTABLE)

        // then
        assert(adapted == conditional)
    }

    @Test
    fun `should adapt to a profile copied from a built-in one`() {
        // given
        val lenientClaude = ToolSchemaProfile.CLAUDE_STRICT.copy {
            name = "CLAUDE_STRICT_WITH_MINIMUM"
            described = described!! - "minimum"
        }
        val schema = schema("""
            {
              "type": "object",
              "properties": {
                "count": {"type": "integer", "minimum": 1, "maximum": 9}
              },
              "required": ["count"]
            }
        """.trimIndent())

        // when
        val adapted = schema.adaptedTo(lenientClaude)

        // then
        adapted sameAsSchema """
            {
              "type": "object",
              "properties": {
                "count": {"type": "integer", "minimum": 1, "description": "maximum: 9"}
              },
              "required": ["count"],
              "additionalProperties": false
            }
        """.trimIndent()
        assert(lenientClaude.strict)
        assert(lenientClaude.toString() == "CLAUDE_STRICT_WITH_MINIMUM")
    }

    @Test
    fun `should report every problem of adapting a schema`() {
        // given
        val schema = schema($$"""
            {
              "type": "object",
              "properties": {
                "a": {"not": {"type": "string"}},
                "b": {"type": "object", "additionalProperties": {"type": "string"}},
                "c": {"$ref": "https://example.com/seat"},
                "d": {"type": "string", "minLength": 1}
              }
            }
        """.trimIndent())

        // when
        val problems = schema.adaptationProblems(ToolSchemaProfile.CLAUDE_STRICT)

        // then
        assert(
            problems.map { it.pointer to it.message } == listOf(
                "/properties/a" to "The keywords [not] are not accepted",
                "/properties/b" to "A map (additionalProperties with a schema) is not accepted: use a list of key and value entries",
                "/properties/c" to "The reference 'https://example.com/seat' to another document is not accepted"
            )
        )
        assertFailsWith<IllegalArgumentException> {
            schema.adaptedTo(ToolSchemaProfile.CLAUDE_STRICT)
        } should {
            have(message == "The keywords [not] are not accepted, at #/properties/a")
        }
    }

    @Test
    fun `should report no problems of a schema which can be adapted`() {
        assert(ToolSchemaProfile.BUILT_IN.all { bookFlight.adaptationProblems(it).isEmpty() })
    }

    @Test
    fun `should report the problems of a schema referring to itself without following it forever`() {
        // when
        val problems = ToolSchemaProfile.BUILT_IN.associate { profile ->
            profile.name to linkedList.adaptationProblems(profile).map { it.message }.distinct().size
        }

        // then
        assert(problems == mapOf("PORTABLE" to 1, "OPENAI_STRICT" to 0, "CLAUDE_STRICT" to 1, "GEMINI_OPENAPI" to 1))
    }

    @Test
    fun `should list the built-in profiles`() {
        assert(
            ToolSchemaProfile.BUILT_IN.map { it.name } == listOf("PORTABLE", "OPENAI_STRICT", "CLAUDE_STRICT", "GEMINI_OPENAPI")
        )
    }

    @Test
    fun `should fail to adapt an unknown keyword unless the profile is portable`() {
        // given
        val custom = schema("""
            {
              "type": "object",
              "properties": {
                "a": {"type": "string", "nullable": true, "x-owner": "team"}
              }
            }
        """.trimIndent())

        // when
        val portable = custom.adaptedTo(ToolSchemaProfile.PORTABLE)

        // then
        assert(portable == custom)

        assertFailsWith<IllegalArgumentException> {
            // when
            custom.adaptedTo(ToolSchemaProfile.CLAUDE_STRICT)
        } should {
            have(message == "The keywords [nullable] are not accepted, at #/properties/a")
        }
    }

    @Test
    fun `should drop the extensions and the identifying keywords for a strict mode`() {
        // given
        val schema = schema($$"""
            {
              "$schema": "https://json-schema.org/draft/2020-12/schema",
              "$id": "https://example.com/tool.json",
              "$comment": "internal",
              "type": "object",
              "properties": {
                "a": {"type": "string", "x-owner": "team"}
              },
              "required": ["a"]
            }
        """.trimIndent())

        // when
        val adapted = schema.adaptedTo(ToolSchemaProfile.CLAUDE_STRICT)

        // then
        adapted sameAsSchema """
            {
              "type": "object",
              "properties": {
                "a": {"type": "string"}
              },
              "required": ["a"],
              "additionalProperties": false
            }
        """.trimIndent()
    }

}
