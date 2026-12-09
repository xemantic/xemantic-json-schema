/*
 * Copyright 2025-2026 Kazimierz Pogoda / Xemantic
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

package com.xemantic.json.schema

import com.xemantic.kotlin.data.api.DataApi
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonUnquotedLiteral

/**
 * A [JSON Schema](https://json-schema.org/):
 * either one of the boolean schemas, [Schema.True] and [Schema.False],
 * or a [JsonSchema] object.
 *
 * A schema can be read wherever it is found:
 * as a whole document, or nested in another one, like an OpenAPI specification.
 * Reading is lenient and lossless — see [JsonSchema].
 */
@Serializable(with = SchemaSerializer::class)
public sealed interface Schema {

    /**
     * The `true` schema, which every instance is valid against.
     */
    public object True : Schema {
        override fun toString(): String = "true"
    }

    /**
     * The `false` schema, which no instance is valid against.
     */
    public object False : Schema {
        override fun toString(): String = "false"
    }

}

/**
 * A JSON Schema object.
 *
 * It declares every keyword of [JSON Schema 2020-12](https://json-schema.org/draft/2020-12), and only these:
 * a keyword another specification adds, like the `discriminator` of OpenAPI,
 * is kept in [unknownProperties], and read from there through a [SchemaKeyword] this specification's library declares.
 * All the keywords apply regardless of [type],
 * so a schema can, e.g., declare [properties] without declaring a `type`,
 * which real-world specifications often do.
 *
 * Decoding never fails on a JSON object:
 * - a keyword starting with `x-` is kept in [extensions],
 * - any other keyword which is not declared here, or whose value does not fit the declared type
 *   (e.g. the boolean `exclusiveMinimum` of OpenAPI 3.0), is kept in [unknownProperties].
 *
 * Encoding writes all of them back, so a decoded schema is encoded into an equal JSON object.
 * Use [diagnostics] to find the keywords which ended up in [unknownProperties].
 *
 * Numbers keep their exact literal, see [JsonNumber],
 * and JSON values, like the ones of [const] or [default], are kept as [JsonElement]s,
 * so that the JSON `null` ([kotlinx.serialization.json.JsonNull]) differs from an absent keyword (`null`).
 *
 * See [learnjsonschema.com](https://www.learnjsonschema.com/2020-12/) for a reference of each keyword.
 */
@Serializable(with = JsonSchemaSerializer::class)
@DataApi
public class JsonSchema(

    // core

    /**
     * The `$schema` keyword: the URI of the dialect (meta-schema) of this schema.
     */
    public val schema: String? = null,

    /**
     * The `$id` keyword: the canonical URI of this schema.
     */
    public val id: String? = null,

    /**
     * The `$anchor` keyword: a plain name fragment identifying this schema.
     */
    public val anchor: String? = null,

    /**
     * The `$dynamicAnchor` keyword.
     */
    public val dynamicAnchor: String? = null,

    /**
     * The `$ref` keyword: the URI reference of a schema this one applies, e.g. `#/components/schemas/User`.
     */
    public val ref: String? = null,

    /**
     * The `$dynamicRef` keyword.
     */
    public val dynamicRef: String? = null,

    /**
     * The `$vocabulary` keyword of a meta-schema: the vocabularies it uses, and whether they are required.
     */
    public val vocabulary: Map<String, Boolean>? = null,

    /**
     * The `$comment` keyword: a comment for schema maintainers.
     */
    public val comment: String? = null,

    /**
     * The `$defs` keyword: the schemas defined for reuse, by name.
     */
    public val defs: Map<String, Schema>? = null,

    /**
     * The `definitions` keyword, the predecessor of [defs] in older drafts.
     */
    public val definitions: Map<String, Schema>? = null,

    // validation of any instance

    /**
     * The `type` keyword: the JSON types an instance can have.
     *
     * A single type is encoded as a string, and more of them as an array.
     */
    public val type: Set<JsonType>? = null,

    /**
     * The `enum` keyword: the only values an instance can take.
     */
    public val enum: List<JsonElement>? = null,

    /**
     * The `const` keyword: the only value an instance can take.
     */
    public val const: JsonElement? = null,

    // meta-data

    public val title: String? = null,

    public val description: String? = null,

    /**
     * The `default` keyword: the value an absent instance is assumed to have.
     */
    public val default: JsonElement? = null,

    public val deprecated: Boolean? = null,

    public val readOnly: Boolean? = null,

    public val writeOnly: Boolean? = null,

    public val examples: List<JsonElement>? = null,

    // format

    /**
     * The `format` keyword: a known [SchemaFormat], or an [SchemaFormat.Unknown] one.
     */
    public val format: SchemaFormat? = null,

    // applicators

    public val allOf: List<Schema>? = null,

    public val anyOf: List<Schema>? = null,

    public val oneOf: List<Schema>? = null,

    public val not: Schema? = null,

    /**
     * The `if` keyword.
     */
    public val ifSchema: Schema? = null,

    /**
     * The `then` keyword.
     */
    public val thenSchema: Schema? = null,

    /**
     * The `else` keyword.
     */
    public val elseSchema: Schema? = null,

    public val dependentSchemas: Map<String, Schema>? = null,

    // numbers

    public val multipleOf: JsonNumber? = null,

    public val maximum: JsonNumber? = null,

    public val exclusiveMaximum: JsonNumber? = null,

    public val minimum: JsonNumber? = null,

    public val exclusiveMinimum: JsonNumber? = null,

    // strings

    public val maxLength: Long? = null,

    public val minLength: Long? = null,

    /**
     * The `pattern` keyword: a regular expression, in the ECMA-262 dialect, a string has to match.
     */
    public val pattern: String? = null,

    public val contentEncoding: String? = null,

    public val contentMediaType: String? = null,

    public val contentSchema: Schema? = null,

    // arrays

    public val prefixItems: List<Schema>? = null,

    /**
     * The `items` keyword: the schema of the array items not covered by [prefixItems].
     */
    public val items: Schema? = null,

    public val contains: Schema? = null,

    public val maxItems: Long? = null,

    public val minItems: Long? = null,

    public val uniqueItems: Boolean? = null,

    public val maxContains: Long? = null,

    public val minContains: Long? = null,

    public val unevaluatedItems: Schema? = null,

    // objects

    /**
     * The `properties` keyword: the schemas of object properties, by name.
     */
    public val properties: Map<String, Schema>? = null,

    public val patternProperties: Map<String, Schema>? = null,

    /**
     * The `additionalProperties` keyword: the schema of the properties
     * not covered by [properties] and [patternProperties],
     * often [Schema.False] to forbid them.
     */
    public val additionalProperties: Schema? = null,

    public val propertyNames: Schema? = null,

    public val maxProperties: Long? = null,

    public val minProperties: Long? = null,

    /**
     * The `required` keyword: the names of the properties which have to be present.
     */
    public val required: List<String>? = null,

    public val dependentRequired: Map<String, List<String>>? = null,

    public val unevaluatedProperties: Schema? = null,

    // the rest

    /**
     * The specification extensions: the keywords starting with `x-`, e.g. `x-stainless-const`.
     *
     * @throws IllegalArgumentException if a key does not start with `x-`.
     */
    public val extensions: Map<String, JsonElement>? = null,

    /**
     * The keywords not declared by this class, or whose values do not fit their declared types.
     *
     * @throws IllegalArgumentException if a key starts with `x-`, which makes it one of the [extensions],
     *   or if it is the name of a keyword this schema holds a value of, as only one of the two can be encoded.
     */
    public val unknownProperties: Map<String, JsonElement>? = null

) : Schema {

    init {
        // the `type` keyword requires at least one type, a decoded empty array is kept in unknownProperties
        require(type == null || type.isNotEmpty()) { "The type of a schema cannot be empty" }
        // an encoded schema has to be decoded into an equal one
        if (extensions != null || unknownProperties != null) {
            @OptIn(InternalJsonSchemaApi::class)
            jsonSchemaKeywords.requireLossless(this)
        }
    }

    /**
     * Renders this schema as pretty-printed JSON.
     */
    override fun toString(): String = toJsonString()

}

/**
 * Builds a [JsonSchema] of the given [type], and the optional other [types], from the properties assigned in [block].
 *
 * E.g. `JsonSchema(JsonType.String) { minLength = 1 }`.
 */
public fun JsonSchema(
    type: JsonType,
    vararg types: JsonType,
    block: JsonSchemaBuilder.() -> Unit = {}
): JsonSchema = JsonSchema {
    type(type, *types)
    block()
}

/**
 * Sets the [JsonSchemaBuilder.type] to the given [type], and the optional other [types].
 *
 * At least one type is required, as the `type` keyword does not allow an empty array.
 */
public fun JsonSchemaBuilder.type(type: JsonType, vararg types: JsonType) {
    this.type = setOf(type) + types
}

/**
 * Adds the given name-schema pairs to the [JsonSchemaBuilder.properties], replacing the ones of the same names.
 */
public fun JsonSchemaBuilder.properties(vararg properties: Pair<String, Schema>) {
    this.properties = this.properties.orEmpty() + properties
}

/**
 * Adds the given [names] to the [JsonSchemaBuilder.required] properties, each of them once.
 */
public fun JsonSchemaBuilder.required(vararg names: String) {
    required = (required.orEmpty() + names).distinct()
}

/**
 * Adds the given string [values] to the [JsonSchemaBuilder.enum].
 */
public fun JsonSchemaBuilder.enum(vararg values: String) {
    enum = enum.orEmpty() + values.map(::JsonPrimitive)
}

/**
 * Sets the [JsonSchemaBuilder.const] to the given string [value].
 */
public fun JsonSchemaBuilder.const(value: String) {
    const = JsonPrimitive(value)
}

/**
 * Sets the [JsonSchemaBuilder.const] to the given boolean [value].
 */
public fun JsonSchemaBuilder.const(value: Boolean) {
    const = JsonPrimitive(value)
}

/**
 * Sets the [JsonSchemaBuilder.const] to the given integer [value].
 */
public fun JsonSchemaBuilder.const(value: Long) {
    const = JsonPrimitive(value)
}

/**
 * Sets the [JsonSchemaBuilder.const] to the given [value], written like a [JsonNumber] of it.
 */
public fun JsonSchemaBuilder.const(value: Double) {
    const = value.toJsonValue()
}

/**
 * Sets the [JsonSchemaBuilder.default] to the given string [value].
 */
public fun JsonSchemaBuilder.default(value: String) {
    default = JsonPrimitive(value)
}

/**
 * Sets the [JsonSchemaBuilder.default] to the given boolean [value].
 */
public fun JsonSchemaBuilder.default(value: Boolean) {
    default = JsonPrimitive(value)
}

/**
 * Sets the [JsonSchemaBuilder.default] to the given integer [value].
 */
public fun JsonSchemaBuilder.default(value: Long) {
    default = JsonPrimitive(value)
}

/**
 * Sets the [JsonSchemaBuilder.default] to the given [value], written like a [JsonNumber] of it.
 */
public fun JsonSchemaBuilder.default(value: Double) {
    default = value.toJsonValue()
}

/**
 * Sets the [JsonSchemaBuilder.minimum] to the given integer [value].
 */
public fun JsonSchemaBuilder.minimum(value: Long) {
    minimum = JsonNumber(value)
}

/**
 * Sets the [JsonSchemaBuilder.minimum] to the given [value].
 */
public fun JsonSchemaBuilder.minimum(value: Double) {
    minimum = JsonNumber(value)
}

/**
 * Sets the [JsonSchemaBuilder.maximum] to the given integer [value].
 */
public fun JsonSchemaBuilder.maximum(value: Long) {
    maximum = JsonNumber(value)
}

/**
 * Sets the [JsonSchemaBuilder.maximum] to the given [value].
 */
public fun JsonSchemaBuilder.maximum(value: Double) {
    maximum = JsonNumber(value)
}

/**
 * Sets the [JsonSchemaBuilder.exclusiveMinimum] to the given integer [value].
 */
public fun JsonSchemaBuilder.exclusiveMinimum(value: Long) {
    exclusiveMinimum = JsonNumber(value)
}

/**
 * Sets the [JsonSchemaBuilder.exclusiveMinimum] to the given [value].
 */
public fun JsonSchemaBuilder.exclusiveMinimum(value: Double) {
    exclusiveMinimum = JsonNumber(value)
}

/**
 * Sets the [JsonSchemaBuilder.exclusiveMaximum] to the given integer [value].
 */
public fun JsonSchemaBuilder.exclusiveMaximum(value: Long) {
    exclusiveMaximum = JsonNumber(value)
}

/**
 * Sets the [JsonSchemaBuilder.exclusiveMaximum] to the given [value].
 */
public fun JsonSchemaBuilder.exclusiveMaximum(value: Double) {
    exclusiveMaximum = JsonNumber(value)
}

/**
 * Sets the [JsonSchemaBuilder.multipleOf] to the given integer [value].
 */
public fun JsonSchemaBuilder.multipleOf(value: Long) {
    multipleOf = JsonNumber(value)
}

/**
 * Sets the [JsonSchemaBuilder.multipleOf] to the given [value].
 */
public fun JsonSchemaBuilder.multipleOf(value: Double) {
    multipleOf = JsonNumber(value)
}

// an unquoted literal is written as it is, while a JsonPrimitive of a Double is written differently by each platform
private fun Double.toJsonValue(): JsonElement =
    @OptIn(ExperimentalSerializationApi::class) JsonUnquotedLiteral(JsonNumber(this).literal)
