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

/**
 * What the tool use (function calling) of an LLM API accepts as the schema of the input of a tool.
 *
 * A schema is adapted to a profile with [adaptedTo].
 * The rules follow the documentation of the providers as of 2026-12-09, and may lag behind it.
 *
 * @property strict whether the provider guarantees an input valid against the adapted schema,
 *   which is requested with the `strict` flag of the tool, see [ToolDefinition.strict].
 */
public enum class ToolSchemaProfile(
    public val strict: Boolean,
    internal val rules: Rules
) {

    /**
     * The JSON Schema every provider reads when it is not strict, for a model of an unknown provider:
     * the referred schemas are repeated in place, the alternatives are `anyOf`,
     * and the constraints of numbers, of lengths and of sizes are moved to the description, where every model reads them.
     *
     * A schema referring to itself cannot be adapted, as it cannot be repeated in place.
     */
    PORTABLE(
        strict = false,
        rules = Rules(
            inlineRefs = true,
            maps = true,
            rootUnion = true,
            unknownKeywords = true,
            described = buildSet {
                addAll(NUMERIC)
                addAll(LENGTHS)
                addAll(SIZES)
                add("minItems")
            }
        )
    ),

    /**
     * The [strict mode](https://developers.openai.com/api/docs/guides/structured-outputs) of the function calling of the OpenAI API:
     * every property is required, the ones which were optional admitting `null` instead,
     * every object forbids additional properties, and the schemas are defined in `$defs`.
     *
     * The model sends `null` for an optional property it leaves out,
     * so the `Json` decoding the input needs `coerceInputValues = true` to use the default value of a property which is not nullable.
     */
    OPENAI_STRICT(
        strict = true,
        rules = Rules(
            defsKeyword = true,
            recursion = true,
            closeObjects = true,
            requireAll = true,
            // not documented either way, so the form the Claude API insists on is used here too
            typeNextToAnyOf = false,
            dropCore = true,
            described = buildSet {
                addAll(LENGTHS)
                addAll(PROPERTY_COUNTS)
                addAll(ANNOTATIONS)
                add("uniqueItems")
                add("default")
            },
            formats = setOf("date-time", "time", "date", "duration", "email", "hostname", "ipv4", "ipv6", "uuid")
        )
    ),

    /**
     * The [strict tool use](https://platform.claude.com/docs/en/build-with-claude/structured-outputs) of the Claude API:
     * every object forbids additional properties, and the constraints the API rejects are moved to the description.
     *
     * A schema referring to itself cannot be adapted, and neither can one with more than 24 optional properties,
     * or with more than 16 properties of a union type — limits which the API applies to all the strict tools of a request together.
     */
    CLAUDE_STRICT(
        strict = true,
        rules = Rules(
            closeObjects = true,
            typeNextToAnyOf = false,
            allOf = true,
            dropCore = true,
            described = buildSet {
                addAll(NUMERIC)
                addAll(LENGTHS)
                addAll(PROPERTY_COUNTS)
                addAll(ANNOTATIONS)
                add("maxItems")
                add("uniqueItems")
            },
            maxMinItems = 1,
            formats = setOf(
                "date-time", "time", "date", "duration", "email", "hostname", "uri", "ipv4", "ipv6", "uuid"
            ),
            maxOptionalProperties = 24,
            maxUnionProperties = 16
        )
    ),

    /**
     * The `parameters` of a function declaration of the Gemini API, which are not a JSON Schema,
     * but a subset of the [Schema Object of OpenAPI 3.0](https://ai.google.dev/api/caching#Schema):
     * the referred schemas are repeated in place, a nullable type is marked with `nullable`, and a `const` becomes an `enum`.
     *
     * The `parametersJsonSchema` of the same API takes a JSON Schema instead — use [PORTABLE] for it.
     */
    GEMINI_OPENAPI(
        strict = false,
        rules = Rules(
            inlineRefs = true,
            stripAdditionalProperties = true,
            dropCore = true,
            openApi = true,
            described = buildSet {
                addAll(ANNOTATIONS)
                add("exclusiveMinimum")
                add("exclusiveMaximum")
                add("multipleOf")
                add("uniqueItems")
            }
        )
    )

}

/**
 * Adapts this schema, the schema of the input of a tool, to what the [profile] accepts.
 *
 * What the profile does not accept is rewritten when it can be said another way —
 * e.g. a constraint is moved to the description — and fails the adaptation otherwise:
 * the result is never a schema the API of the provider would reject for a reason the profile knows.
 *
 * The adapted schema is what is sent to the model, while the input of the tool is still best validated against this one.
 *
 * @throws IllegalArgumentException if the schema cannot be adapted, naming the JSON Pointer of what cannot be.
 */
public fun JsonSchema.adaptedTo(
    profile: ToolSchemaProfile
): JsonSchema = Adaptation(profile.rules, this).adapt()

private val NUMERIC = setOf("minimum", "maximum", "exclusiveMinimum", "exclusiveMaximum", "multipleOf")

private val LENGTHS = setOf("minLength", "maxLength")

private val SIZES = setOf("maxItems", "uniqueItems", "minProperties", "maxProperties")

private val PROPERTY_COUNTS = setOf("minProperties", "maxProperties")

private val ANNOTATIONS = setOf(
    "deprecated", "readOnly", "writeOnly", "examples", "contentEncoding", "contentMediaType"
)
