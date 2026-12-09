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
 * An unknown [SchemaFormat] is not reported, since the `format` keyword is open by design.
 *
 * @param vocabulary the keywords which another specification adds to JSON Schema, like the ones of OpenAPI.
 *   Such a keyword is not reported, unless its value is not a valid one,
 *   and what was not recognized in its value is reported by [SchemaKeyword.diagnostics].
 * @param pointer the JSON Pointer of this schema in the document it is a part of, which the pointers of the findings start with:
 *   a [SchemaKeyword] holding schemas passes the one it is given, to report them where they are.
 */
public fun Schema.diagnostics(
    vocabulary: List<SchemaKeyword<*>> = emptyList(),
    pointer: String = ""
): List<SchemaDiagnostic> = buildList {
    collectDiagnostics(this@diagnostics, pointer, Vocabulary(vocabulary), this)
}

private class Vocabulary(val keywords: List<SchemaKeyword<*>>) {

    private val byName = keywords.associateBy { it.name }

    operator fun get(name: String): SchemaKeyword<*>? = byName[name]

}

private fun collectDiagnostics(
    schema: Schema,
    pointer: String,
    vocabulary: Vocabulary,
    diagnostics: MutableList<SchemaDiagnostic>
) {
    if (schema !is JsonSchema) return
    schema.unknownProperties?.forEach { [name, value] ->
        val keyword = vocabulary[name]?.takeUnless { it.isExtension }
        val found = keyword?.valueDiagnostics(value, "$pointer/${name.escapeJsonPointer()}", vocabulary)
        diagnostics += when {
            found != null -> found
            // a keyword JsonSchema declares too is reported as such
            keyword != null && jsonSchemaKeywords.keyword(name) == null -> listOf(keyword.invalidValue(value, pointer))
            else -> unknownPropertyDiagnostics(mapOf(name to value), jsonSchemaKeywords, pointer)
        }
    }
    schema.extensions?.forEach { [name, value] ->
        val keyword = vocabulary[name]?.takeIf { it.isExtension } ?: return@forEach
        diagnostics += keyword.valueDiagnostics(value, "$pointer/${name.escapeJsonPointer()}", vocabulary)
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
    pointer: String,
    vocabulary: Vocabulary
): List<SchemaDiagnostic>? = decodeOrNull(element)?.let { diagnostics(it, pointer, vocabulary.keywords) }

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
 * The direct subschemas of this schema, by their [JSON Pointers](https://datatracker.ietf.org/doc/html/rfc6901)
 * relative to it, e.g. `/properties/name` or `/anyOf/0`, in the order of the keywords.
 *
 * Use [walk] for the subschemas of all levels, and [mapSubschemas] to replace them.
 */
public fun JsonSchema.subschemas(): Map<String, Schema> = buildMap {
    fun add(keyword: String, schema: Schema?) {
        if (schema != null) put("/$keyword", schema)
    }
    fun addAll(keyword: String, schemas: List<Schema>?) {
        schemas?.forEachIndexed { index, schema -> put("/$keyword/$index", schema) }
    }
    fun addAll(keyword: String, schemas: Map<String, Schema>?) {
        schemas?.forEach { [name, schema] -> put("/$keyword/${name.escapeJsonPointer()}", schema) }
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
 * This schema and the subschemas of all its levels, each with its
 * [JSON Pointer](https://datatracker.ietf.org/doc/html/rfc6901) relative to this schema, which is empty for the schema itself.
 * A schema comes before its subschemas.
 *
 * E.g. the references of a schema are `walk().mapNotNull { (it.second as? JsonSchema)?.ref }`.
 * A reference is not followed, so the walk always ends — see [resolve].
 */
public fun Schema.walk(): Sequence<Pair<String, Schema>> = sequence {
    walk(this@walk, pointer = "")
}

private suspend fun SequenceScope<Pair<String, Schema>>.walk(schema: Schema, pointer: String) {
    yield(pointer to schema)
    if (schema is JsonSchema) schema.subschemas().forEach { [location, subschema] ->
        walk(subschema, pointer + location)
    }
}

/**
 * The schema of this document which the [ref] refers to: this schema itself for `#`,
 * or the subschema at the JSON Pointer of a reference like `#/$defs/Address`.
 *
 * Returns `null` if there is no such subschema, and for a reference this schema alone cannot resolve:
 * one to another document (`https://example.com/schemas/address`), or to an `$anchor` (`#address`).
 *
 * The reference is a URI, so a percent-encoded character of it is decoded: `#/$defs/Box%3CInt%3E` refers to `Box<Int>`.
 * A reference which refers to nothing when decoded is tried as it is written, as many schemas do not encode what they should.
 */
public fun JsonSchema.resolve(ref: String): Schema? {
    if (!ref.startsWith("#")) return null
    val fragment = ref.substring(1)
    val decoded = fragment.percentDecoded()
    return resolvePointer(decoded) ?: if (decoded != fragment) resolvePointer(fragment) else null
}

private fun JsonSchema.resolvePointer(pointer: String): Schema? {
    var remaining = pointer
    if (remaining.isNotEmpty() && !remaining.startsWith("/")) return null
    var current: Schema = this
    while (remaining.isNotEmpty()) {
        val [location, subschema] = (current as? JsonSchema)?.subschemas()?.entries?.firstOrNull {
            remaining == it.key || remaining.startsWith(it.key + "/")
        } ?: return null
        current = subschema
        remaining = remaining.removePrefix(location)
    }
    return current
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
 * This string with its percent-encoded characters (`%3C`), in UTF-8, decoded. A `%` which does not start one stays.
 */
private fun String.percentDecoded(): String {
    if ('%' !in this) return this
    val decoded = StringBuilder()
    val bytes = mutableListOf<Byte>()
    fun flush() {
        if (bytes.isNotEmpty()) {
            decoded.append(bytes.toByteArray().decodeToString())
            bytes.clear()
        }
    }
    var index = 0
    while (index < length) {
        val high = if (this[index] == '%') getOrNull(index + 1)?.digitToIntOrNull(16) else null
        val low = if (high != null) getOrNull(index + 2)?.digitToIntOrNull(16) else null
        if (high != null && low != null) {
            bytes += (high * 16 + low).toByte()
            index += 3
        } else {
            flush()
            decoded.append(this[index])
            index++
        }
    }
    flush()
    return decoded.toString()
}

/**
 * This string escaped as a reference token of a [JSON Pointer](https://datatracker.ietf.org/doc/html/rfc6901):
 * `~` as `~0`, and `/` as `~1`, so the name `a/b` of a definition is referred as `#/$defs/a~1b`.
 */
public fun String.escapeJsonPointer(): String = replace("~", "~0").replace("/", "~1")

/**
 * This reference token of a [JSON Pointer](https://datatracker.ietf.org/doc/html/rfc6901) unescaped:
 * `~1` as `/`, and `~0` as `~`, the reverse of [escapeJsonPointer].
 */
public fun String.unescapeJsonPointer(): String = replace("~1", "/").replace("~0", "~")
