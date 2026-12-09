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

import com.xemantic.json.schema.test.sameAsSchema
import kotlinx.serialization.Serializable
import kotlin.test.Test

class NullabilityTest {

    @Suppress("unused") // it is used to generate schema
    enum class Switch { ON, OFF }

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Nulls(
        val name: String?,
        val nick: String? = null,
        val switch: Switch?,
        val tags: List<String?>,
        val scores: Map<String, Int?>?
    )

    @Test
    fun `should admit null for a nullable type`() {
        // when
        val schema = jsonSchemaOf<String?>()

        // then
        schema sameAsSchema """
            {
              "type": ["string", "null"]
            }
        """.trimIndent()
    }

    @Test
    fun `should admit null for nullable properties and require the ones without a default value`() {
        // when
        val schema = jsonSchemaOf<Nulls>()

        // then
        schema sameAsSchema """
            {
              "type": "object",
              "properties": {
                "name": {
                  "type": ["string", "null"]
                },
                "nick": {
                  "type": ["string", "null"]
                },
                "switch": {
                  "type": ["string", "null"],
                  "enum": ["ON", "OFF", null]
                },
                "tags": {
                  "type": "array",
                  "items": {
                    "type": ["string", "null"]
                  }
                },
                "scores": {
                  "type": ["object", "null"],
                  "additionalProperties": {
                    "type": ["integer", "null"]
                  }
                }
              },
              "required": ["name", "switch", "tags", "scores"]
            }
        """.trimIndent()
    }

    @Test
    fun `should make nullable properties optional and not null without explicit nulls`() {
        // given
        val generator = JsonSchemaGenerator { explicitNulls = false }

        // when
        val schema = generator.schemaOf<Nulls>()

        // then
        schema sameAsSchema """
            {
              "type": "object",
              "properties": {
                "name": {
                  "type": "string"
                },
                "nick": {
                  "type": "string"
                },
                "switch": {
                  "type": "string",
                  "enum": ["ON", "OFF"]
                },
                "tags": {
                  "type": "array",
                  "items": {
                    "type": ["string", "null"]
                  }
                },
                "scores": {
                  "type": "object",
                  "additionalProperties": {
                    "type": ["integer", "null"]
                  }
                }
              },
              "required": ["tags"]
            }
        """.trimIndent()
    }

}
