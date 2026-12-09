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
import com.xemantic.json.schema.JsonSchemaBuilder
import com.xemantic.json.schema.JsonType
import com.xemantic.json.schema.Schema
import com.xemantic.json.schema.copy
import com.xemantic.json.schema.mapSubschemas
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/**
 * What a [ToolSchemaProfile] accepts.
 *
 * @property inlineRefs whether the referred schemas are repeated in place, as the provider does not resolve references.
 * @property defsKeyword whether the schemas have to be defined in `$defs`, not in `definitions`.
 * @property recursion whether a schema may refer to itself.
 * @property maps whether `additionalProperties` may be a schema, describing a map.
 * @property closeObjects whether every object has to forbid additional properties.
 * @property stripAdditionalProperties whether the `additionalProperties` keyword is not known to the provider.
 * @property requireAll whether every property has to be required, an optional one admitting `null` instead.
 * @property typeNextToAnyOf whether `anyOf` may stand next to `type`.
 * @property allOf whether `allOf` is accepted.
 * @property rootUnion whether the root schema may be a union.
 * @property unknownKeywords whether the keywords which are not the ones of JSON Schema are kept.
 * @property dropCore whether the keywords identifying a schema (`$schema`, `$id`, …) are removed.
 * @property openApi whether the schema is a Schema Object of OpenAPI 3.0: `nullable` instead of the `null` type,
 *   `enum` instead of `const`, and an `enum` of strings only.
 * @property described the keywords moved to the description.
 * @property maxMinItems the highest `minItems` accepted, a higher one being moved to the description.
 * @property formats the formats accepted, any other one being moved to the description; all of them if `null`.
 * @property maxOptionalProperties the highest number of optional properties accepted.
 * @property maxUnionProperties the highest number of schemas of a union type accepted.
 */
internal class Rules(
    val inlineRefs: Boolean = false,
    val defsKeyword: Boolean = false,
    val recursion: Boolean = false,
    val maps: Boolean = false,
    val closeObjects: Boolean = false,
    val stripAdditionalProperties: Boolean = false,
    val requireAll: Boolean = false,
    val typeNextToAnyOf: Boolean = true,
    val allOf: Boolean = false,
    val rootUnion: Boolean = false,
    val unknownKeywords: Boolean = false,
    val dropCore: Boolean = false,
    val openApi: Boolean = false,
    val described: Set<String> = emptySet(),
    val maxMinItems: Long? = null,
    val formats: Set<String>? = null,
    val maxOptionalProperties: Int? = null,
    val maxUnionProperties: Int? = null
)

/**
 * A single adaptation of a schema: the definitions of the root schema are what its references are resolved against.
 */
internal class Adaptation(
    private val rules: Rules,
    private val root: JsonSchema
) {

    /** The schemas defined by the root schema, by the reference to each. */
    private val defined: Map<String, Schema> = buildMap {
        root.definitions?.forEach { put("#/definitions/${it.key.escapeJsonPointer()}", it.value) }
        root.defs?.forEach { put("#/\$defs/${it.key.escapeJsonPointer()}", it.value) }
    }

    /** With [Rules.inlineRefs]: the references being repeated in place. */
    private val inlining = mutableListOf<String>()

    private var optionalProperties = 0

    private var unionProperties = 0

    fun adapt(): JsonSchema {
        if (!rules.inlineRefs && !rules.recursion) requireNoRecursion()
        // the definitions of a schema repeated in place are not needed anymore
        val body = if (rules.inlineRefs) root.withoutDefinitions() else root
        var adapted = adapt(body, pointer = "", isRoot = true) as JsonSchema
        if (rules.defsKeyword) adapted = adapted.definingInDefs()
        rules.maxOptionalProperties?.let { max ->
            if (optionalProperties > max) fail("$optionalProperties optional properties, while at most $max are accepted", "")
        }
        rules.maxUnionProperties?.let { max ->
            if (unionProperties > max) fail("$unionProperties schemas of a union type, while at most $max are accepted", "")
        }
        return adapted
    }

    private fun adapt(
        schema: Schema,
        pointer: String,
        isRoot: Boolean = false
    ): Schema {
        if (schema !is JsonSchema) return schema
        requireSupported(schema, pointer, isRoot)
        var s: JsonSchema = schema
        s.ref?.let { ref ->
            if (rules.inlineRefs) return inlined(s, ref, pointer)
            if (!ref.startsWith("#")) fail("The reference '$ref' to another document is not accepted", pointer)
            if (rules.defsKeyword && ref.startsWith("#/definitions/")) {
                s = s.copy { this.ref = "#/\$defs/" + ref.removePrefix("#/definitions/") }
            }
        }
        s = s.mapSubschemas { relative, subschema -> adapt(subschema, pointer + relative) }
        s.oneOf?.let { alternatives ->
            if (s.anyOf != null) fail("oneOf next to anyOf cannot be said as a single anyOf", pointer)
            s = s.copy {
                anyOf = alternatives
                oneOf = null
            }
        }
        if (isRoot) {
            if (s.type != setOf(JsonType.Object)) fail("The schema of the input of a tool must be of the object type", pointer)
            if (s.anyOf != null && !rules.rootUnion) {
                fail("The schema of the input of a tool cannot be a union: make it a property of a class", pointer)
            }
        }
        if (!rules.typeNextToAnyOf) s = s.withAnyOfAlone(pointer)
        if (rules.openApi) s = s.asOpenApi(pointer)
        s = s.withAdditionalProperties(pointer)
        if (rules.requireAll) s = s.requiringAll()
        s = s.describingConstraints()
        if (rules.dropCore) {
            s = s.copy {
                this.schema = null
                id = null
                anchor = null
                comment = null
            }
        }
        if (!rules.unknownKeywords) s = s.copy { extensions = null }
        count(s, isRoot)
        return s
    }

    private fun requireSupported(
        schema: JsonSchema,
        pointer: String,
        isRoot: Boolean
    ) {
        val unsupported = buildList {
            fun check(keyword: String, value: Any?) {
                if (value != null) add(keyword)
            }
            check("not", schema.not)
            check("if", schema.ifSchema)
            check("then", schema.thenSchema)
            check("else", schema.elseSchema)
            check("dependentSchemas", schema.dependentSchemas)
            check("dependentRequired", schema.dependentRequired)
            check("patternProperties", schema.patternProperties)
            check("propertyNames", schema.propertyNames)
            check("unevaluatedProperties", schema.unevaluatedProperties)
            check("unevaluatedItems", schema.unevaluatedItems)
            check("prefixItems", schema.prefixItems)
            check("contains", schema.contains)
            check("minContains", schema.minContains)
            check("maxContains", schema.maxContains)
            check("contentSchema", schema.contentSchema)
            check($$"$dynamicRef", schema.dynamicRef)
            check($$"$dynamicAnchor", schema.dynamicAnchor)
            check($$"$vocabulary", schema.vocabulary)
            if (!rules.allOf) check("allOf", schema.allOf)
            if (!isRoot) {
                // a reference is resolved against the root schema only
                check($$"$defs", schema.defs)
                check("definitions", schema.definitions)
            }
            if (!rules.unknownKeywords) schema.unknownProperties?.let { addAll(it.keys) }
        }
        if (unsupported.isNotEmpty()) {
            fail("The keywords $unsupported are not accepted", pointer)
        }
        if (!rules.unknownKeywords) {
            schema.type?.filterIsInstance<JsonType.Unknown>()?.firstOrNull()?.let {
                fail("The unknown type '${it.name}' is not accepted", pointer)
            }
        }
    }

    /**
     * Repeats the schema the [ref] refers to in place of the [referring] one, whose annotations take precedence.
     */
    private fun inlined(
        referring: JsonSchema,
        ref: String,
        pointer: String
    ): Schema {
        if (ref == "#" || ref in inlining) {
            fail("A schema referring to itself ('$ref') cannot be repeated in place", pointer)
        }
        val target = defined[ref] ?: fail("The reference '$ref' is not one to a definition of the root schema", pointer)
        val siblings = referring.copy {
            this.ref = null
            title = null
            description = null
            default = null
            deprecated = null
            readOnly = null
            writeOnly = null
            examples = null
        }
        if (siblings != JsonSchema { }) {
            fail("The keywords next to the reference '$ref' cannot be merged with the schema it refers to", pointer)
        }
        if (target !is JsonSchema) return target
        val merged = target.copy {
            referring.title?.let { title = it }
            referring.description?.let { description = it }
            referring.default?.let { default = it }
            referring.deprecated?.let { deprecated = it }
            referring.readOnly?.let { readOnly = it }
            referring.writeOnly?.let { writeOnly = it }
            referring.examples?.let { examples = it }
        }
        inlining += ref
        try {
            return adapt(merged, pointer)
        } finally {
            inlining.removeLast()
        }
    }

    /**
     * Removes the `type` next to `anyOf`, which says nothing when every alternative states a type it admits.
     */
    private fun JsonSchema.withAnyOfAlone(pointer: String): JsonSchema {
        val alternatives = anyOf ?: return this
        var s = this
        type?.let { types ->
            val implied = alternatives.all { it is JsonSchema && it.type != null && types.containsAll(it.type!!) }
            if (!implied) fail("The type next to anyOf is not implied by the alternatives, and is not accepted there", pointer)
            s = s.copy { type = null }
        }
        val others = s.copy {
            anyOf = null
            title = null
            description = null
            default = null
            defs = null
            definitions = null
        }
        if (others != JsonSchema { }) fail("anyOf is accepted next to annotations only", pointer)
        return s
    }

    private fun JsonSchema.asOpenApi(pointer: String): JsonSchema {
        var s = this
        var nullable = false
        s.type?.let { types ->
            if (types.size > 1 && JsonType.Null in types) {
                nullable = true
                s = s.copy { type = types - JsonType.Null }
            }
            if (s.type!!.size > 1) fail("A schema of the types ${s.type!!.map { it.name }} cannot be of a single type", pointer)
        }
        s.anyOf?.let { alternatives ->
            val others = alternatives.filterNot { it.isNullType() }
            if (others.size < alternatives.size) {
                nullable = true
                val only = others.singleOrNull()
                val alone = s.copy {
                    anyOf = null
                    title = null
                    description = null
                    default = null
                    type = null
                } == JsonSchema { }
                s = if (only is JsonSchema && alone) {
                    // the only alternative left is the schema itself
                    val outer = s
                    only.copy {
                        outer.title?.let { title = it }
                        outer.description?.let { description = it }
                        outer.default?.let { default = it }
                    }
                } else {
                    s.copy { anyOf = others }
                }
            }
        }
        s.enum?.let { values ->
            // null is not a value of an enum there, but what a nullable schema admits
            if (JsonNull in values) {
                nullable = true
                s = s.copy { enum = values - JsonNull }
            }
        }
        if (nullable) s = s.copy { unknownProperties = unknownProperties.orEmpty() + ("nullable" to JsonPrimitive(true)) }
        s.const?.let { constant ->
            val text = (constant as? JsonPrimitive)?.takeIf { it.isString }
            s = if (text != null) {
                s.copy {
                    const = null
                    enum = listOf(text)
                }
            } else {
                s.copy {
                    const = null
                    if (type == null) type = constant.type()?.let(::setOf)
                    description = described(description, listOf("constant: $constant"))
                }
            }
        }
        s.enum?.let { values ->
            val strings = values.all { it is JsonPrimitive && it.isString }
            s = if (strings) {
                if (s.type == null) s.copy { type = setOf(JsonType.String) } else s
            } else {
                s.copy {
                    enum = null
                    description = described(description, listOf("one of: ${values.joinToString(", ")}"))
                }
            }
        }
        return s
    }

    private fun JsonSchema.withAdditionalProperties(pointer: String): JsonSchema {
        val additional = additionalProperties
        if (additional is JsonSchema && !rules.maps) {
            fail("A map (additionalProperties with a schema) is not accepted: use a list of key and value entries", pointer)
        }
        if (rules.stripAdditionalProperties) {
            return if (additional == null) this else copy { additionalProperties = null }
        }
        if (!rules.closeObjects) return this
        if (additional == Schema.True) fail("An object admitting additional properties is not accepted", pointer)
        val isObject = type?.contains(JsonType.Object) == true || properties != null
        // a union is closed by its alternatives: closed itself, it would forbid every property of theirs
        val isUnion = anyOf != null || allOf != null
        return if (isObject && !isUnion && additional == null) copy { additionalProperties = Schema.False } else this
    }

    /**
     * Requires every property, the ones which were optional admitting `null` instead.
     */
    private fun JsonSchema.requiringAll(): JsonSchema {
        val props = properties ?: return this
        val wasRequired = required.orEmpty()
        return copy {
            properties = props.mapValues { if (it.key in wasRequired) it.value else it.value.admittingNull() }
            required = (wasRequired + props.keys).distinct()
        }
    }

    private fun Schema.admittingNull(): Schema {
        if (this !is JsonSchema) return this
        val types = type
        val alternatives = anyOf
        return when {
            types != null && JsonType.Null in types -> this
            alternatives != null && alternatives.any { it.isNullType() } -> this
            alternatives != null -> copy { anyOf = alternatives + JsonSchema(JsonType.Null) }
            // an enum, or a const, does not admit null by its type alone
            types != null && enum == null && const == null -> copy { type = types + JsonType.Null }
            else -> {
                val inner = this
                JsonSchema {
                    title = inner.title
                    description = inner.description
                    anyOf = listOf(
                        inner.copy {
                            title = null
                            description = null
                        },
                        JsonSchema(JsonType.Null)
                    )
                }
            }
        }
    }

    /**
     * Moves the constraints the profile does not accept to the description, where the model still reads them.
     */
    private fun JsonSchema.describingConstraints(): JsonSchema {
        val source = this
        val phrases = mutableListOf<String>()
        fun JsonSchemaBuilder.move(keyword: String, value: Any?, phrase: String, clear: JsonSchemaBuilder.() -> Unit) {
            if (value != null && keyword in rules.described) {
                phrases += phrase
                clear()
            }
        }
        val adapted = copy {
            move("minimum", source.minimum, "minimum: ${source.minimum?.literal}") { minimum = null }
            move("exclusiveMinimum", source.exclusiveMinimum, "exclusive minimum: ${source.exclusiveMinimum?.literal}") {
                exclusiveMinimum = null
            }
            move("maximum", source.maximum, "maximum: ${source.maximum?.literal}") { maximum = null }
            move("exclusiveMaximum", source.exclusiveMaximum, "exclusive maximum: ${source.exclusiveMaximum?.literal}") {
                exclusiveMaximum = null
            }
            move("multipleOf", source.multipleOf, "multiple of: ${source.multipleOf?.literal}") { multipleOf = null }
            move("minLength", source.minLength, "minimum length: ${source.minLength}") { minLength = null }
            move("maxLength", source.maxLength, "maximum length: ${source.maxLength}") { maxLength = null }
            source.minItems?.let { min ->
                val max = rules.maxMinItems
                if ("minItems" in rules.described || (max != null && min > max)) {
                    phrases += "minimum items: $min"
                    minItems = null
                }
            }
            move("maxItems", source.maxItems, "maximum items: ${source.maxItems}") { maxItems = null }
            move("uniqueItems", source.uniqueItems?.takeIf { it }, "unique items") { uniqueItems = null }
            if (source.uniqueItems == false && "uniqueItems" in rules.described) uniqueItems = null
            move("minProperties", source.minProperties, "minimum properties: ${source.minProperties}") { minProperties = null }
            move("maxProperties", source.maxProperties, "maximum properties: ${source.maxProperties}") { maxProperties = null }
            source.format?.let { format ->
                if (rules.formats != null && format.name !in rules.formats) {
                    phrases += "format: ${format.name}"
                    this.format = null
                }
            }
            move("contentEncoding", source.contentEncoding, "content encoding: ${source.contentEncoding}") {
                contentEncoding = null
            }
            move("contentMediaType", source.contentMediaType, "content media type: ${source.contentMediaType}") {
                contentMediaType = null
            }
            move("default", source.default, "default: ${source.default}") { default = null }
            move("examples", source.examples, "examples: ${source.examples?.joinToString(", ")}") { examples = null }
            move("deprecated", source.deprecated?.takeIf { it }, "deprecated") { deprecated = null }
            if (source.deprecated == false && "deprecated" in rules.described) deprecated = null
            move("readOnly", source.readOnly?.takeIf { it }, "read-only") { readOnly = null }
            if (source.readOnly == false && "readOnly" in rules.described) readOnly = null
            move("writeOnly", source.writeOnly?.takeIf { it }, "write-only") { writeOnly = null }
            if (source.writeOnly == false && "writeOnly" in rules.described) writeOnly = null
        }
        return if (phrases.isEmpty()) adapted else adapted.copy { description = described(description, phrases) }
    }

    private fun count(schema: JsonSchema, isRoot: Boolean) {
        schema.properties?.let { props ->
            optionalProperties += props.keys.count { it !in schema.required.orEmpty() }
        }
        if (!isRoot && (schema.anyOf != null || (schema.type?.size ?: 0) > 1)) unionProperties++
    }

    /**
     * Fails if a schema refers to itself, directly or through the schemas it refers to.
     */
    private fun requireNoRecursion() {
        val done = mutableSetOf<String>()
        val visiting = mutableListOf<String>()
        fun visit(ref: String) {
            if (ref == "#" || ref in visiting) fail("A schema referring to itself ('$ref') is not accepted", "")
            if (!done.add(ref)) return
            val target = defined[ref] as? JsonSchema ?: return
            visiting += ref
            target.refs().forEach(::visit)
            visiting.removeLast()
        }
        root.withoutDefinitions().refs().forEach(::visit)
        defined.keys.forEach(::visit)
    }

    private fun JsonSchema.definingInDefs(): JsonSchema {
        val legacy = definitions ?: return this
        val current = defs.orEmpty()
        (legacy.keys intersect current.keys).firstOrNull()?.let {
            fail("The schema '$it' is defined in both definitions and \$defs", "")
        }
        return copy {
            defs = current + legacy
            definitions = null
        }
    }

}

private fun JsonSchema.withoutDefinitions(): JsonSchema = copy {
    defs = null
    definitions = null
}

/**
 * The references of this schema and of all its subschemas.
 */
private fun JsonSchema.refs(): List<String> = buildList {
    fun collect(schema: Schema) {
        if (schema !is JsonSchema) return
        schema.ref?.let(::add)
        schema.mapSubschemas { _, subschema ->
            collect(subschema)
            subschema
        }
    }
    collect(this@refs)
}

private fun String.escapeJsonPointer(): String = replace("~", "~0").replace("/", "~1")

private fun Schema.isNullType(): Boolean = this is JsonSchema && this == JsonSchema(JsonType.Null)

private fun JsonElement.type(): JsonType? = when {
    this is JsonNull -> JsonType.Null
    this !is JsonPrimitive -> null
    isString -> JsonType.String
    booleanOrNull != null -> JsonType.Boolean
    else -> JsonType.Number
}

private fun described(
    description: String?,
    phrases: List<String>
): String = phrases.joinToString(", ").let { if (description == null) it else "$description ($it)" }

private fun fail(
    message: String,
    pointer: String
): Nothing = throw IllegalArgumentException("$message, at #$pointer")
