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
package com.xemantic.json.schema

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/**
 * A keyword which another specification adds to JSON Schema,
 * like the `discriminator` of OpenAPI, having a value of type [V].
 *
 * A [JsonSchema] declares only the keywords of JSON Schema itself.
 * Any other one is kept as it was read, in [JsonSchema.unknownProperties],
 * or in [JsonSchema.extensions] if its name starts with `x-`.
 * A library of the specification adding the keyword declares it as a [SchemaKeyword],
 * to read it from there, to set it when building a schema, and to make it known to [diagnostics]:
 *
 * ```
 * val Nullable = SchemaKeyword("nullable", Boolean.serializer())
 *
 * val schema = JsonSchema(JsonType.String) { this[Nullable] = true }
 * schema[Nullable] // true
 * schema.diagnostics(vocabulary = listOf(Nullable))
 * ```
 *
 * The keyword can also have the name of one [JsonSchema] declares, when its value is of another type there,
 * like the boolean `exclusiveMinimum` of OpenAPI 3.0: such a value is kept in [JsonSchema.unknownProperties] too.
 *
 * Implement this interface, instead of calling the [SchemaKeyword] function,
 * for a keyword whose value has [diagnostics] of its own.
 */
public interface SchemaKeyword<V : Any> {

    /**
     * The name of the keyword, e.g. `discriminator`.
     */
    public val name: String

    /**
     * The serializer of the value of the keyword.
     *
     * It should be strict: failing on a JSON value of another type instead of coercing it.
     */
    public val serializer: KSerializer<V>

    /**
     * Reports what was not recognized in the [value] of this keyword, located at the [pointer].
     */
    public fun diagnostics(value: V, pointer: String): List<SchemaDiagnostic> = emptyList()

    /**
     * Reports what was not recognized in the [value] of this keyword, located at the [pointer],
     * given the [vocabulary] the schema holding the keyword is diagnosed with.
     *
     * Override this one for a keyword whose value holds schemas, like the `dependencies` of draft-07,
     * to report them with the same vocabulary: `schema.diagnostics(vocabulary, pointer)`.
     * By default, it is the [diagnostics] which do not need the vocabulary.
     */
    public fun diagnostics(
        value: V,
        pointer: String,
        vocabulary: List<SchemaKeyword<*>>
    ): List<SchemaDiagnostic> = diagnostics(value, pointer)

}

/**
 * Declares a [SchemaKeyword] of the given [name], whose value is read and written by the [serializer].
 */
public fun <V : Any> SchemaKeyword(
    name: String,
    serializer: KSerializer<V>
): SchemaKeyword<V> = SimpleSchemaKeyword(name, serializer)

private class SimpleSchemaKeyword<V : Any>(
    override val name: String,
    override val serializer: KSerializer<V>
) : SchemaKeyword<V> {
    override fun toString(): String = name
}

/**
 * The value of the [keyword] in this schema,
 * or `null` if the keyword is absent, or its value is not a valid one.
 *
 * The value is decoded on every call.
 */
public operator fun <V : Any> JsonSchema.get(
    keyword: SchemaKeyword<V>
): V? = keyword.valueIn(extensions, unknownProperties)

/**
 * The value of the [keyword] in the schema under construction,
 * or `null` if the keyword is absent, or its value is not a valid one.
 */
public operator fun <V : Any> JsonSchemaBuilder.get(
    keyword: SchemaKeyword<V>
): V? = keyword.valueIn(extensions, unknownProperties)

/**
 * Sets the [value] of the [keyword] in the schema under construction, or removes the keyword if the value is `null`.
 */
public operator fun <V : Any> JsonSchemaBuilder.set(keyword: SchemaKeyword<V>, value: V?) {
    val name = keyword.name
    fun Map<String, JsonElement>?.changed(): Map<String, JsonElement>? = if (value == null) {
        this?.minus(name)?.ifEmpty { null }
    } else {
        orEmpty() + (name to Json.encodeToJsonElement(keyword.serializer, value))
    }
    if (keyword.isExtension) {
        extensions = extensions.changed()
    } else {
        unknownProperties = unknownProperties.changed()
    }
}

/**
 * Whether the keyword is kept in [JsonSchema.extensions], instead of [JsonSchema.unknownProperties].
 */
internal val SchemaKeyword<*>.isExtension: Boolean get() = name.startsWith("x-")

/**
 * Decodes the [element] as the value of this keyword, or returns `null` if it is not a valid one.
 */
internal fun <V : Any> SchemaKeyword<V>.decodeOrNull(element: JsonElement): V? = try {
    Json.decodeFromJsonElement(serializer, element)
} catch (_: IllegalArgumentException) {
    // a SerializationException, or a requirement of the decoded value
    null
}

private fun <V : Any> SchemaKeyword<V>.valueIn(
    extensions: Map<String, JsonElement>?,
    unknownProperties: Map<String, JsonElement>?
): V? = (if (isExtension) extensions else unknownProperties)?.get(name)?.let { decodeOrNull(it) }
