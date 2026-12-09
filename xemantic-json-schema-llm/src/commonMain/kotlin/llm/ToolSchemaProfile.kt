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
import com.xemantic.kotlin.data.api.DataApi

/**
 * What the tool use (function calling) of an LLM API accepts as the schema of the input of a tool.
 *
 * A schema is adapted to a profile with [adaptedTo].
 * The rules of the built-in profiles — [PORTABLE], [OPENAI_STRICT], [CLAUDE_STRICT] and [GEMINI_OPENAPI] —
 * follow the documentation of the providers as of 2026-12-09, and may lag behind it.
 * When they do, or for a provider which has no profile here, copy the closest one and change its rules:
 *
 * ```
 * val profile = ToolSchemaProfile.CLAUDE_STRICT.copy {
 *     name = "CLAUDE_STRICT_WITH_MINIMUM"
 *     described = described!! - "minimum" // the API accepts the keyword now
 * }
 * ```
 */
@DataApi
public class ToolSchemaProfile(

    /**
     * The name of the profile, which is also its `toString()`.
     */
    public val name: String,

    /**
     * Whether the provider guarantees an input valid against the adapted schema,
     * which is requested with the `strict` flag of the tool.
     */
    public val strict: Boolean = false,

    /**
     * Whether the referred schemas are repeated in place, as the provider does not resolve references.
     */
    public val inlineRefs: Boolean = false,

    /**
     * Whether keywords may stand next to `$ref`.
     * If not, a reference with a description, or another keyword, next to it becomes the only alternative of an `anyOf`,
     * the form a nullable reference has, which keeps the keywords next to the `anyOf` instead.
     */
    public val refSiblings: Boolean = true,

    /**
     * Whether the schemas have to be defined in `$defs`, not in `definitions`.
     */
    public val defsKeyword: Boolean = false,

    /**
     * Whether a schema may refer to itself.
     */
    public val recursion: Boolean = false,

    /**
     * Whether `additionalProperties` may be a schema, describing a map.
     */
    public val maps: Boolean = false,

    /**
     * Whether every object has to forbid additional properties.
     */
    public val closeObjects: Boolean = false,

    /**
     * Whether the `additionalProperties` keyword is not known to the provider, and is removed.
     */
    public val stripAdditionalProperties: Boolean = false,

    /**
     * Whether every property has to be required, an optional one admitting `null` instead.
     */
    public val requireAll: Boolean = false,

    /**
     * Whether `anyOf` may stand next to `type`.
     */
    public val typeNextToAnyOf: Boolean = true,

    /**
     * Whether `allOf` is accepted.
     */
    public val allOf: Boolean = false,

    /**
     * Whether the root schema may be a union.
     */
    public val rootUnion: Boolean = false,

    /**
     * Whether the keywords of JSON Schema no other rule speaks of — `not`, `if`, `patternProperties`, `prefixItems`,
     * `contains`, `allOf` and the like — are kept, as an API which is not strict ignores the ones it does not apply.
     * If not, they fail the adaptation.
     */
    public val lenient: Boolean = false,

    /**
     * Whether the keywords which are not the ones of JSON Schema are kept.
     * If not, the extensions (`x-…`) are removed, and any other such keyword fails the adaptation.
     */
    public val unknownKeywords: Boolean = false,

    /**
     * Whether the keywords identifying a schema (`$schema`, `$id`, `$anchor`, `$comment`) are removed.
     */
    public val dropCore: Boolean = false,

    /**
     * Whether the schema is a Schema Object of OpenAPI 3.0: `nullable` instead of the `null` type,
     * `enum` instead of `const`, and an `enum` of strings only.
     */
    public val openApi: Boolean = false,

    /**
     * The keywords moved to the description, where the model still reads them, by name:
     * `minimum`, `maximum`, `exclusiveMinimum`, `exclusiveMaximum`, `multipleOf`, `minLength`, `maxLength`,
     * `minItems`, `maxItems`, `uniqueItems`, `minProperties`, `maxProperties`, `propertyNames`,
     * `contentEncoding`, `contentMediaType`, `default`, `examples`, `deprecated`, `readOnly` and `writeOnly`.
     * Any other name is ignored.
     *
     * Of `propertyNames`, only a `pattern` and an `enum` can be described.
     */
    public val described: Set<String> = emptySet(),

    /**
     * The highest `minItems` accepted, a higher one being moved to the description. Any, if `null`.
     */
    public val maxMinItems: Long? = null,

    /**
     * The formats accepted, any other one being moved to the description. All of them, if `null`.
     */
    public val formats: Set<String>? = null,

    /**
     * The highest number of optional properties accepted in the whole schema. Any, if `null`.
     */
    public val maxOptionalProperties: Int? = null,

    /**
     * The highest number of schemas of a union type accepted in the whole schema. Any, if `null`.
     */
    public val maxUnionProperties: Int? = null

) {

    override fun toString(): String = name

    public companion object {

        /**
         * The JSON Schema every provider reads when it is not strict, for a model of an unknown provider:
         * the referred schemas are repeated in place, the alternatives are `anyOf`,
         * and the constraints of numbers, of lengths, of sizes and of the keys of a map are moved to the description,
         * where every model reads them.
         * A keyword of JSON Schema which cannot be said another way, like `not`, is kept.
         *
         * A schema referring to itself cannot be adapted, as it cannot be repeated in place.
         */
        public val PORTABLE: ToolSchemaProfile = ToolSchemaProfile {
            name = "PORTABLE"
            inlineRefs = true
            maps = true
            rootUnion = true
            lenient = true
            unknownKeywords = true
            described = NUMERIC + LENGTHS + SIZES + KEYS + "minItems"
        }

        /**
         * The [strict mode](https://developers.openai.com/api/docs/guides/structured-outputs) of the function calling of the OpenAI API:
         * every property is required, the ones which were optional admitting `null` instead,
         * every object forbids additional properties, and the schemas are defined in `$defs`.
         * A reference with a description next to it, which the API rejects, becomes the only alternative of an `anyOf`.
         *
         * The model sends `null` for an optional property it leaves out,
         * so the `Json` decoding the input needs `coerceInputValues = true` to use the default value of a property which is not nullable.
         */
        public val OPENAI_STRICT: ToolSchemaProfile = ToolSchemaProfile {
            name = "OPENAI_STRICT"
            strict = true
            refSiblings = false
            defsKeyword = true
            recursion = true
            closeObjects = true
            requireAll = true
            // not documented either way, so the form the Claude API insists on is used here too
            typeNextToAnyOf = false
            dropCore = true
            described = LENGTHS + PROPERTY_COUNTS + KEYS + ANNOTATIONS + "uniqueItems" + "default"
            formats = setOf("date-time", "time", "date", "duration", "email", "hostname", "ipv4", "ipv6", "uuid")
        }

        /**
         * The [strict tool use](https://platform.claude.com/docs/en/build-with-claude/structured-outputs) of the Claude API:
         * every object forbids additional properties, and the constraints the API rejects are moved to the description.
         *
         * A schema referring to itself cannot be adapted, and neither can one with more than 24 optional properties,
         * or with more than 16 properties of a union type — limits which the API applies to all the strict tools of a request together.
         */
        public val CLAUDE_STRICT: ToolSchemaProfile = ToolSchemaProfile {
            name = "CLAUDE_STRICT"
            strict = true
            closeObjects = true
            typeNextToAnyOf = false
            allOf = true
            dropCore = true
            described = NUMERIC + LENGTHS + PROPERTY_COUNTS + KEYS + ANNOTATIONS + "maxItems" + "uniqueItems"
            maxMinItems = 1
            formats = setOf(
                "date-time", "time", "date", "duration", "email", "hostname", "uri", "ipv4", "ipv6", "uuid"
            )
            maxOptionalProperties = 24
            maxUnionProperties = 16
        }

        /**
         * The `parameters` of a function declaration of the Gemini API, which are not a JSON Schema,
         * but a subset of the [Schema Object of OpenAPI 3.0](https://ai.google.dev/api/caching#Schema):
         * the referred schemas are repeated in place, a nullable type is marked with `nullable`, and a `const` becomes an `enum`.
         *
         * The `parametersJsonSchema` of the same API takes a JSON Schema instead — use [PORTABLE] for it.
         */
        public val GEMINI_OPENAPI: ToolSchemaProfile = ToolSchemaProfile {
            name = "GEMINI_OPENAPI"
            inlineRefs = true
            stripAdditionalProperties = true
            dropCore = true
            openApi = true
            described = KEYS + ANNOTATIONS + "exclusiveMinimum" + "exclusiveMaximum" + "multipleOf" + "uniqueItems"
        }

        /**
         * The profiles this library defines.
         */
        public val BUILT_IN: List<ToolSchemaProfile> = listOf(PORTABLE, OPENAI_STRICT, CLAUDE_STRICT, GEMINI_OPENAPI)

    }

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
 * @throws IllegalArgumentException if the schema cannot be adapted, naming the first of the [adaptationProblems].
 */
public fun JsonSchema.adaptedTo(
    profile: ToolSchemaProfile
): JsonSchema {
    val adaptation = Adaptation(profile, this)
    val adapted = adaptation.adapt()
    adaptation.problems.firstOrNull()?.let { throw IllegalArgumentException(it.toString()) }
    return adapted
}

/**
 * Everything which keeps this schema from being adapted to the [profile], in the order it is found in the schema:
 * [adaptedTo] fails with the first of these problems, and succeeds if there are none.
 *
 * Use it to check a schema which is not yours to fix one problem at a time, like the one of an MCP tool,
 * or to show all that has to change in a class at once.
 */
public fun JsonSchema.adaptationProblems(
    profile: ToolSchemaProfile
): List<AdaptationProblem> = Adaptation(profile, this).apply { adapt() }.problems.toList()

/**
 * What a [ToolSchemaProfile] does not accept in a schema, and cannot be said another way, see [adaptationProblems].
 *
 * @property pointer the [JSON Pointer](https://datatracker.ietf.org/doc/html/rfc6901) of the schema the problem is in,
 *   relative to the adapted schema, e.g. `/properties/labels`, and empty for the adapted schema itself.
 * @property message the description of the problem.
 */
@DataApi
public class AdaptationProblem(
    public val pointer: String,
    public val message: String
) {

    /**
     * The message of the [IllegalArgumentException] of [adaptedTo]: the [message] and the [pointer] as a reference.
     */
    override fun toString(): String = "$message, at #$pointer"

}

private val NUMERIC = setOf("minimum", "maximum", "exclusiveMinimum", "exclusiveMaximum", "multipleOf")

private val LENGTHS = setOf("minLength", "maxLength")

private val SIZES = setOf("maxItems", "uniqueItems", "minProperties", "maxProperties")

private val PROPERTY_COUNTS = setOf("minProperties", "maxProperties")

private val KEYS = setOf("propertyNames")

private val ANNOTATIONS = setOf(
    "deprecated", "readOnly", "writeOnly", "examples", "contentEncoding", "contentMediaType"
)
