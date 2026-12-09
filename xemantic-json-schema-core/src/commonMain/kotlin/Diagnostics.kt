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

@file:OptIn(InternalJsonSchemaApi::class)

package com.xemantic.json.schema

import com.xemantic.kotlin.data.api.DataApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/**
 * The kind of a [SchemaDiagnostic].
 */
public enum class SchemaDiagnosticKind {

    /**
     * A declared keyword whose value does not fit its type,
     * e.g. the boolean `exclusiveMinimum` of OpenAPI 3.0.
     */
    INVALID_VALUE,

    /**
     * An undeclared keyword which is likely a misspelling of a declared one,
     * e.g. `min_items` instead of `minItems`.
     */
    MISSPELLED_KEYWORD,

    /**
     * An undeclared keyword, e.g. one of an older JSON Schema draft, like `$recursiveRef`.
     */
    UNKNOWN_KEYWORD,

    /**
     * A declared keyword whose value is well-formed, but not one this library knows,
     * e.g. the JSON type `float`.
     *
     * The value is kept as it is, e.g. as a [JsonType.Unknown].
     */
    UNKNOWN_VALUE

}

/**
 * A finding of [diagnostics] about a keyword which ended up in the `unknownProperties` of a decoded object,
 * or whose value is not known.
 *
 * @property pointer the [JSON Pointer](https://datatracker.ietf.org/doc/html/rfc6901) of the keyword,
 *   relative to the diagnosed schema, e.g. `/properties/items/min_items`.
 * @property keyword the name of the keyword.
 * @property kind the kind of the finding.
 * @property message the description of the finding.
 */
@DataApi
public class SchemaDiagnostic(
    public val pointer: String,
    public val keyword: String,
    public val kind: SchemaDiagnosticKind,
    public val message: String
)

/**
 * Reports the keywords of this schema, and of all its subschemas,
 * which were not recognized when it was decoded, and are therefore kept in `unknownProperties`,
 * together with the [JsonType.Unknown] types.
 *
 * Decoding a schema never fails on such keywords, so this is the way to find out about them.
 * An unknown [StringFormat] is not reported, since the `format` keyword is open by design.
 *
 * @param vocabulary the keywords which another specification adds to JSON Schema, like the ones of OpenAPI.
 *   Such a keyword is not reported, unless its value is not a valid one,
 *   and what was not recognized in its value is reported by [SchemaKeyword.diagnostics].
 */
public fun Schema.diagnostics(
    vocabulary: List<SchemaKeyword<*>> = emptyList()
): List<SchemaDiagnostic> = buildList {
    collectDiagnostics(this@diagnostics, pointer = "", vocabulary.associateBy { it.name }, this)
}

private fun collectDiagnostics(
    schema: Schema,
    pointer: String,
    vocabulary: Map<String, SchemaKeyword<*>>,
    diagnostics: MutableList<SchemaDiagnostic>
) {
    if (schema !is JsonSchema) return
    schema.unknownProperties?.forEach { [name, value] ->
        val keyword = vocabulary[name]?.takeUnless { it.isExtension }
        val found = keyword?.valueDiagnostics(value, "$pointer/${name.escapeJsonPointer()}")
        diagnostics += when {
            found != null -> found
            // a keyword JsonSchema declares too is reported as such
            keyword != null && jsonSchemaKeywords.keyword(name) == null -> listOf(keyword.invalidValue(value, pointer))
            else -> unknownPropertyDiagnostics(mapOf(name to value), jsonSchemaKeywords, pointer)
        }
    }
    schema.extensions?.forEach { [name, value] ->
        val keyword = vocabulary[name]?.takeIf { it.isExtension } ?: return@forEach
        diagnostics += keyword.valueDiagnostics(value, "$pointer/${name.escapeJsonPointer()}")
            ?: listOf(keyword.invalidValue(value, pointer))
    }
    schema.type?.filterIsInstance<JsonType.Unknown>()?.forEach { type ->
        diagnostics += SchemaDiagnostic {
            this.pointer = "$pointer/type"
            keyword = "type"
            kind = SchemaDiagnosticKind.UNKNOWN_VALUE
            message = "Unknown JSON type '${type.name}'"
        }
    }
    schema.subschemas().forEach { [location, subschema] ->
        collectDiagnostics(subschema, pointer + location, vocabulary, diagnostics)
    }
}

/**
 * The diagnostics of the [element] as the value of this keyword, or `null` if it is not a valid one.
 */
private fun <V : Any> SchemaKeyword<V>.valueDiagnostics(
    element: JsonElement,
    pointer: String
): List<SchemaDiagnostic>? = decodeOrNull(element)?.let { diagnostics(it, pointer) }

private fun SchemaKeyword<*>.invalidValue(element: JsonElement, pointer: String) = SchemaDiagnostic {
    this.pointer = "$pointer/${name.escapeJsonPointer()}"
    keyword = name
    kind = SchemaDiagnosticKind.INVALID_VALUE
    message = "Invalid value of '$name': ${decodingError(serializer, element)}"
}

/**
 * The diagnostics of the [unknownProperties] of an object read by the [keywords] codec, located at the [pointer].
 */
@InternalJsonSchemaApi
public fun unknownPropertyDiagnostics(
    unknownProperties: Map<String, JsonElement>?,
    keywords: ObjectCodec<*, *>,
    pointer: String
): List<SchemaDiagnostic> = buildList {
    unknownProperties?.forEach { [name, value] ->
        val keyword = keywords.keyword(name)
        val similar = keywords.similarKeyword(name)
        add(SchemaDiagnostic {
            this.pointer = "$pointer/${name.escapeJsonPointer()}"
            this.keyword = name
            if (keyword != null) {
                kind = SchemaDiagnosticKind.INVALID_VALUE
                message = "Invalid value of '$name': ${keyword.decodingError(Json, value)}"
            } else if (similar != null) {
                kind = SchemaDiagnosticKind.MISSPELLED_KEYWORD
                message = "Unknown keyword '$name', did you mean '$similar'?"
            } else {
                kind = SchemaDiagnosticKind.UNKNOWN_KEYWORD
                message = "Unknown keyword '$name'"
            }
        })
    }
}

/**
 * The direct subschemas of this schema, together with their JSON Pointers relative to it.
 */
internal fun JsonSchema.subschemas(): List<Pair<String, Schema>> = buildList {
    fun add(keyword: String, schema: Schema?) {
        if (schema != null) add("/$keyword" to schema)
    }
    fun addAll(keyword: String, schemas: List<Schema>?) {
        schemas?.forEachIndexed { index, schema -> add("/$keyword/$index" to schema) }
    }
    fun addAll(keyword: String, schemas: Map<String, Schema>?) {
        schemas?.forEach { [name, schema] -> add("/$keyword/${name.escapeJsonPointer()}" to schema) }
    }
    add("contentSchema", contentSchema)
    addAll("properties", properties)
    addAll("patternProperties", patternProperties)
    add("additionalProperties", additionalProperties)
    add("propertyNames", propertyNames)
    add("unevaluatedProperties", unevaluatedProperties)
    addAll("dependentSchemas", dependentSchemas)
    addAll("prefixItems", prefixItems)
    add("items", items)
    add("contains", contains)
    add("unevaluatedItems", unevaluatedItems)
    addAll("allOf", allOf)
    addAll("anyOf", anyOf)
    addAll("oneOf", oneOf)
    add("not", not)
    add("if", ifSchema)
    add("then", thenSchema)
    add("else", elseSchema)
    addAll($$"$defs", defs)
    addAll("definitions", definitions)
}

/**
 * Returns a copy of this schema with each of its direct subschemas replaced by the result of the [transform],
 * which is given the [JSON Pointer](https://datatracker.ietf.org/doc/html/rfc6901) of the subschema,
 * relative to this schema, e.g. `/properties/name` or `/anyOf/0`.
 *
 * Only the direct subschemas are visited — a [transform] calling this function on what it is given rewrites the whole tree.
 */
public fun JsonSchema.mapSubschemas(
    transform: (pointer: String, schema: Schema) -> Schema
): JsonSchema {
    fun one(keyword: String, schema: Schema?): Schema? = schema?.let { transform("/$keyword", it) }
    fun list(keyword: String, schemas: List<Schema>?): List<Schema>? = schemas?.mapIndexed { index, schema ->
        transform("/$keyword/$index", schema)
    }
    fun map(keyword: String, schemas: Map<String, Schema>?): Map<String, Schema>? = schemas?.mapValues { [name, schema] ->
        transform("/$keyword/${name.escapeJsonPointer()}", schema)
    }
    val source = this
    return copy {
        contentSchema = one("contentSchema", source.contentSchema)
        properties = map("properties", source.properties)
        patternProperties = map("patternProperties", source.patternProperties)
        additionalProperties = one("additionalProperties", source.additionalProperties)
        propertyNames = one("propertyNames", source.propertyNames)
        unevaluatedProperties = one("unevaluatedProperties", source.unevaluatedProperties)
        dependentSchemas = map("dependentSchemas", source.dependentSchemas)
        prefixItems = list("prefixItems", source.prefixItems)
        items = one("items", source.items)
        contains = one("contains", source.contains)
        unevaluatedItems = one("unevaluatedItems", source.unevaluatedItems)
        allOf = list("allOf", source.allOf)
        anyOf = list("anyOf", source.anyOf)
        oneOf = list("oneOf", source.oneOf)
        not = one("not", source.not)
        ifSchema = one("if", source.ifSchema)
        thenSchema = one("then", source.thenSchema)
        elseSchema = one("else", source.elseSchema)
        defs = map($$"$defs", source.defs)
        definitions = map("definitions", source.definitions)
    }
}

/**
 * This string escaped as a reference token of a JSON Pointer: `~` as `~0`, and `/` as `~1`.
 */
@InternalJsonSchemaApi
public fun String.escapeJsonPointer(): String = replace("~", "~0").replace("/", "~1")
