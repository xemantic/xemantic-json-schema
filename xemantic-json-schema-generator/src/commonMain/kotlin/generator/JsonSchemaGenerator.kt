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

import com.xemantic.json.schema.JsonNumber
import com.xemantic.json.schema.JsonSchema
import com.xemantic.json.schema.JsonSchemaBuilder
import com.xemantic.json.schema.JsonType
import com.xemantic.json.schema.Schema
import com.xemantic.json.schema.SchemaFormat
import com.xemantic.json.schema.copy
import com.xemantic.json.schema.enum
import com.xemantic.json.schema.escapeJsonPointer
import com.xemantic.json.schema.annotation.ContentMediaType
import com.xemantic.json.schema.annotation.Default
import com.xemantic.json.schema.annotation.Description
import com.xemantic.json.schema.annotation.Encoding
import com.xemantic.json.schema.annotation.Examples
import com.xemantic.json.schema.annotation.Format
import com.xemantic.json.schema.annotation.ItemDescription
import com.xemantic.json.schema.annotation.ItemTitle
import com.xemantic.json.schema.annotation.KeyPattern
import com.xemantic.json.schema.annotation.Max
import com.xemantic.json.schema.annotation.MaxItems
import com.xemantic.json.schema.annotation.MaxLength
import com.xemantic.json.schema.annotation.MaxProperties
import com.xemantic.json.schema.annotation.Min
import com.xemantic.json.schema.annotation.MinItems
import com.xemantic.json.schema.annotation.MinLength
import com.xemantic.json.schema.annotation.MinProperties
import com.xemantic.json.schema.annotation.MultipleOf
import com.xemantic.json.schema.annotation.Pattern
import com.xemantic.json.schema.annotation.ReadOnly
import com.xemantic.json.schema.annotation.SchemaDeprecated
import com.xemantic.json.schema.annotation.Title
import com.xemantic.json.schema.annotation.UniqueItems
import com.xemantic.json.schema.annotation.WriteOnly
import com.xemantic.kotlin.data.api.DataApi
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.getContextualDescriptor
import kotlinx.serialization.descriptors.getPolymorphicDescriptors
import kotlinx.serialization.descriptors.nullable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonClassDiscriminator
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNamingStrategy
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.modules.EmptySerializersModule
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.serializer

/**
 * Generates the [JsonSchema] of a [Serializable] type from its [SerialDescriptor],
 * incorporating the annotations of the `com.xemantic.json.schema.annotation` package.
 *
 * The [Default] generator is used like the `Json` of kotlinx.serialization,
 * and a configured one is created with the [JsonSchemaGenerator] function:
 *
 * ```
 * val schema = JsonSchemaGenerator.schemaOf<Address>()
 *
 * val generator = JsonSchemaGenerator {
 *     additionalProperties = false
 *     dialect = JsonSchemaDialect.DRAFT_2020_12
 * }
 * val strict = generator.schemaOf<Address>()
 * ```
 *
 * The generated schema describes what the `Json` format encodes and decodes,
 * so the options named like the ones of `Json` ([JsonSchemaGeneratorConfiguration.explicitNulls],
 * [JsonSchemaGeneratorConfiguration.classDiscriminator], [JsonSchemaGeneratorConfiguration.serializersModule])
 * should have the same values there — a generator created from that `Json` takes them from it:
 *
 * ```
 * val generator = JsonSchemaGenerator(json)
 * ```
 *
 * A property of the `JsonElement` type of kotlinx.serialization is described as any JSON,
 * and a `JsonObject`, or a `JsonArray`, one as any object, or any array.
 * The keys of a map which are enums, or integers, are described with `propertyNames`.
 *
 * An annotation which does not apply to the type of its property, e.g. [MinLength] on an `Int`,
 * and a type which cannot be described, e.g. an interface with no subclasses registered in the
 * [serializersModule][JsonSchemaGeneratorConfiguration.serializersModule],
 * fail the generation with an [IllegalArgumentException] naming the path of the property.
 */
public sealed class JsonSchemaGenerator(
    /**
     * The configuration of this generator.
     */
    public val configuration: JsonSchemaGeneratorConfiguration
) {

    /**
     * Generates the schema of the type described by the [descriptor].
     *
     * @throws IllegalArgumentException if the type cannot be described.
     */
    public fun schemaOf(
        descriptor: SerialDescriptor
    ): JsonSchema = Generation(configuration).generate(descriptor)

    /**
     * The generator of the default configuration.
     */
    public companion object Default : JsonSchemaGenerator(JsonSchemaGeneratorConfiguration())

}

private class ConfiguredJsonSchemaGenerator(
    configuration: JsonSchemaGeneratorConfiguration
) : JsonSchemaGenerator(configuration)

/**
 * Creates a [JsonSchemaGenerator] configured in the [block], starting with the configuration of the [from] generator.
 */
public fun JsonSchemaGenerator(
    from: JsonSchemaGenerator = JsonSchemaGenerator.Default,
    block: JsonSchemaGeneratorConfigurationBuilder.() -> Unit
): JsonSchemaGenerator = ConfiguredJsonSchemaGenerator(from.configuration.copy(block))

/**
 * Creates a [JsonSchemaGenerator] describing what the [json] format encodes and decodes:
 * its [explicitNulls][JsonSchemaGeneratorConfiguration.explicitNulls],
 * [classDiscriminator][JsonSchemaGeneratorConfiguration.classDiscriminator],
 * [serializersModule][JsonSchemaGeneratorConfiguration.serializersModule]
 * and [namingStrategy][JsonSchemaGeneratorConfiguration.namingStrategy] are the ones of the [json].
 * The remaining options are the ones of the [from] generator, and the [block] may set any of them.
 *
 * No other option of the [json] is taken into account.
 */
public fun JsonSchemaGenerator(
    json: Json,
    from: JsonSchemaGenerator = JsonSchemaGenerator.Default,
    block: JsonSchemaGeneratorConfigurationBuilder.() -> Unit = {}
): JsonSchemaGenerator = ConfiguredJsonSchemaGenerator(
    from.configuration.copy {
        explicitNulls = json.configuration.explicitNulls
        classDiscriminator = json.configuration.classDiscriminator
        serializersModule = json.serializersModule
        @OptIn(ExperimentalSerializationApi::class)
        namingStrategy = json.configuration.namingStrategy
        block()
    }
)

/**
 * Generates the schema of the type [T].
 *
 * The title and the description of a schema come from the [Title] and the [Description] annotations of the type,
 * and are replaced with `schemaOf<T>().copy { title = "…" }`.
 *
 * @throws IllegalArgumentException if the type cannot be described.
 */
public inline fun <reified T> JsonSchemaGenerator.schemaOf(): JsonSchema = schemaOf(
    configuration.serializersModule.serializer<T>().descriptor
)

/**
 * The dialect of JSON Schema a [JsonSchemaGenerator] writes.
 */
public enum class JsonSchemaDialect {

    /**
     * [Draft-07](https://json-schema.org/draft-07), where the referred schemas are defined in `definitions`.
     * It is what the tool definitions of the AI APIs are commonly written in.
     */
    DRAFT_07,

    /**
     * [Draft 2020-12](https://json-schema.org/draft/2020-12), where the referred schemas are defined in `$defs`.
     */
    DRAFT_2020_12

}

/**
 * The configuration of a [JsonSchemaGenerator], set in the block of the [JsonSchemaGenerator] function.
 */
@DataApi
public class JsonSchemaGeneratorConfiguration(

    /**
     * Whether the schema of a class is repeated wherever the class is used, instead of being defined once and referred with `$ref`.
     * A class referring to itself is still defined and referred, as it cannot be repeated in place.
     */
    public val inlineRefs: Boolean = false,

    /**
     * The `additionalProperties` keyword of every schema generated for a class,
     * `false` forbidding the properties which are not declared. If `null`, the keyword is omitted.
     * It does not affect the schema of a `Map`, whose `additionalProperties` is the schema of the map values.
     */
    public val additionalProperties: Boolean? = null,

    /**
     * The dialect of the generated schema, deciding where the referred schemas are defined:
     * in `definitions`, or in the `$defs` of [JsonSchemaDialect.DRAFT_2020_12].
     * The `$schema` keyword is not generated.
     */
    public val dialect: JsonSchemaDialect = JsonSchemaDialect.DRAFT_07,

    /**
     * Whether a `null` property is encoded, like the option of the same name of `Json`.
     *
     * If `true`, a nullable property admits the `null` type, and it is required unless it has a default value.
     * If `false`, a nullable property is absent instead of being `null`: its schema does not admit `null`, and it is never required.
     * A nullable item of a list, or a nullable value of a map, admits `null` either way.
     */
    public val explicitNulls: Boolean = true,

    /**
     * The name of the property discriminating the subclasses of a polymorphic class,
     * like the option of the same name of `Json`.
     * A [JsonClassDiscriminator][kotlinx.serialization.json.JsonClassDiscriminator] annotation of the class takes precedence.
     */
    public val classDiscriminator: String = "type",

    /**
     * The module resolving the contextual serializers, and the subclasses of an interface or an open class.
     */
    public val serializersModule: SerializersModule = EmptySerializersModule(),

    /**
     * The strategy renaming the properties of the classes, like the option of the same name of `Json`.
     * As in `Json`, it renames a property named with `@SerialName` too, and it does not rename the values of an enum.
     */
    @property:ExperimentalSerializationApi
    public val namingStrategy: JsonNamingStrategy? = null,

    /**
     * Names the definition of a class of the given serial name, by default replacing the dots with underscores,
     * and naming an interface, or an open class, by its simple name.
     * If two classes get the same name, e.g. `Box<Int>` and `Box<String>`, a number is appended to the latter one.
     */
    public val definitionName: (serialName: String) -> String = ::defaultDefinitionName,

    /**
     * The formats of the types serialized as strings, by serial name, e.g. `com.example.Link` to [SchemaFormat.Uri].
     *
     * They add to the formats of the types known to the generator, and take precedence over them:
     * `kotlin.uuid.Uuid` ([SchemaFormat.Uuid]), `kotlin.time.Duration` ([SchemaFormat.Duration]),
     * `kotlin.time.Instant` and `kotlinx.datetime.Instant` ([SchemaFormat.DateTime]),
     * `kotlinx.datetime.LocalDate` ([SchemaFormat.Date]) and `kotlinx.datetime.LocalTime` ([SchemaFormat.Time]).
     * A [Format][com.xemantic.json.schema.annotation.Format] annotation takes precedence over both.
     */
    public val formats: Map<String, SchemaFormat> = emptyMap()

)

private val UNSIGNED_TYPES = setOf("kotlin.UByte", "kotlin.UShort", "kotlin.UInt", "kotlin.ULong")

/**
 * The JSON types held by the `JsonElement` of kotlinx.serialization, and by its subclasses: none of them means any JSON.
 * Their descriptors do not say it — the one of `JsonElement` is of a sealed class, but with no subclasses to read.
 */
private val JSON_VALUE_TYPES: Map<String, Set<JsonType>> = mapOf(
    "kotlinx.serialization.json.JsonElement" to emptySet(),
    "kotlinx.serialization.json.JsonObject" to setOf(JsonType.Object),
    "kotlinx.serialization.json.JsonArray" to setOf(JsonType.Array),
    "kotlinx.serialization.json.JsonPrimitive" to setOf(JsonType.String, JsonType.Number, JsonType.Boolean, JsonType.Null),
    "kotlinx.serialization.json.JsonNull" to setOf(JsonType.Null)
)

private val BUILT_IN_FORMATS = mapOf(
    "kotlin.uuid.Uuid" to SchemaFormat.Uuid,
    "kotlin.time.Duration" to SchemaFormat.Duration,
    "kotlin.time.Instant" to SchemaFormat.DateTime,
    "kotlinx.datetime.Instant" to SchemaFormat.DateTime,
    "kotlinx.datetime.LocalDate" to SchemaFormat.Date,
    "kotlinx.datetime.LocalTime" to SchemaFormat.Time
)

// an interface, or an open class, has the serial name of its polymorphic serializer: kotlinx.serialization.Polymorphic<Name>
private fun defaultDefinitionName(serialName: String): String = serialName
    .removeSurrounding("kotlinx.serialization.Polymorphic<", ">")
    .replace('.', '_')

/**
 * Generates the schema of the type [T] with the default [JsonSchemaGenerator].
 *
 * It is a shortcut of `JsonSchemaGenerator.schemaOf<T>()` —
 * create a [JsonSchemaGenerator] to configure the generation.
 *
 * @throws IllegalArgumentException if the type cannot be described.
 */
public inline fun <reified T> jsonSchemaOf(): JsonSchema = JsonSchemaGenerator.schemaOf<T>()

/**
 * A single generation of a schema: the definitions gathered on the way belong to the root schema.
 *
 * A class is identified by its [key], not by its serial name, which `Box<Int>` and `Box<String>` share.
 */
private class Generation(
    private val config: JsonSchemaGeneratorConfiguration
) {

    private val names = mutableMapOf<SerialDescriptor, String>()

    private val usedNames = mutableSetOf<String>()

    private val schemas = mutableMapOf<String, JsonSchema>()

    /** The classes whose definitions were generated, or are being generated. */
    private val defined = mutableSetOf<SerialDescriptor>()

    /** With [JsonSchemaGeneratorConfiguration.inlineRefs]: the classes whose schemas are being generated. */
    private val inProgress = mutableSetOf<SerialDescriptor>()

    /** With [JsonSchemaGeneratorConfiguration.inlineRefs]: the classes referring to themselves, still to be defined. */
    private val pending = ArrayDeque<SerialDescriptor>()

    private var rootKey: SerialDescriptor? = null

    private val useDefs = config.dialect == JsonSchemaDialect.DRAFT_2020_12

    fun generate(descriptor: SerialDescriptor): JsonSchema {
        val schema = schema(descriptor, emptyList(), ROOT)
        while (pending.isNotEmpty()) {
            val key = pending.removeFirst()
            val name = nameOf(key)
            if (name !in schemas) {
                inProgress.clear()
                inProgress += key
                schemas[name] = structure(key, key.annotations, definitionRef(name))
            }
        }
        return schema.copy {
            if (schemas.isNotEmpty()) {
                if (useDefs) defs = schemas.toMap() else definitions = schemas.toMap()
            }
        }
    }

    /**
     * @param outerMeta the annotations of the property, and of the value classes wrapping the type.
     * @param allowNull whether a nullable type admits `null` here.
     * @param outerNullable whether a value class wrapping the type is nullable.
     */
    private fun schema(
        descriptor: SerialDescriptor,
        outerMeta: List<Annotation>,
        path: String,
        allowNull: Boolean = true,
        outerNullable: Boolean = false
    ): JsonSchema {
        var d = descriptor
        var declaredNullable = outerNullable || d.isNullable
        if (d.kind == CONTEXTUAL) {
            d = @OptIn(ExperimentalSerializationApi::class) config.serializersModule.getContextualDescriptor(d)
                ?: fail("No contextual serializer of '${d.typeName}' is registered in the serializersModule", path)
            declaredNullable = declaredNullable || d.isNullable
        }
        if (d.isInline) {
            // a value class is encoded as the value it wraps
            val wrapped = d.elements().single()
            val schema = schema(
                wrapped.descriptor,
                buildList {
                    addAll(outerMeta)
                    addAll(d.annotations)
                    addAll(wrapped.annotations)
                },
                path,
                allowNull,
                declaredNullable
            )
            // an unsigned type is encoded as a non-negative integer, unless a @Min says more
            val unbounded = schema.minimum == null && schema.exclusiveMinimum == null
            return if (d.typeName in UNSIGNED_TYPES && unbounded) schema.copy { minimum = JsonNumber(0) } else schema
        }
        val nullable = allowNull && declaredNullable
        val meta = outerMeta + d.annotations
        JSON_VALUE_TYPES[d.typeName]?.let { return jsonValueSchema(it, meta, path, nullable) }
        return when (d.kind) {
            PrimitiveKind.STRING -> stringSchema(d, meta, path, nullable)
            PrimitiveKind.CHAR -> charSchema(meta, path, nullable)
            PrimitiveKind.INT,
            PrimitiveKind.LONG,
            PrimitiveKind.SHORT,
            PrimitiveKind.BYTE -> numericSchema(JsonType.Integer, meta, path, nullable)
            PrimitiveKind.FLOAT,
            PrimitiveKind.DOUBLE -> numericSchema(JsonType.Number, meta, path, nullable)
            PrimitiveKind.BOOLEAN -> {
                meta.requireApplicable("a boolean", path) { false }
                JsonSchema {
                    type = types(JsonType.Boolean, nullable)
                    common(meta, stringLike = false, path)
                }
            }
            SerialKind.ENUM -> enumSchema(d, meta, path, nullable)
            StructureKind.LIST -> arraySchema(d, meta, path, nullable)
            StructureKind.MAP -> mapSchema(d, meta, path, nullable)
            StructureKind.CLASS,
            StructureKind.OBJECT,
            @OptIn(ExperimentalSerializationApi::class) PolymorphicKind.SEALED,
            @OptIn(ExperimentalSerializationApi::class) PolymorphicKind.OPEN ->
                structureOrRef(d, outerMeta, path, nullable)
            else -> fail("The type '${d.typeName}' of the kind ${d.kind} cannot be described by a schema", path)
        }
    }

    private fun stringSchema(
        descriptor: SerialDescriptor,
        meta: List<Annotation>,
        path: String,
        nullable: Boolean
    ): JsonSchema {
        meta.requireApplicable("a string", path) {
            it is MinLength || it is MaxLength || it.isStringContent()
        }
        return JsonSchema {
            type = types(JsonType.String, nullable)
            common(meta, stringLike = true, path)
            minLength = meta.find<MinLength>()?.let { size(it.value, "MinLength", path) }
            maxLength = meta.find<MaxLength>()?.let { size(it.value, "MaxLength", path) }
            stringContent(meta)
            if (format == null) format = config.formats[descriptor.typeName] ?: BUILT_IN_FORMATS[descriptor.typeName]
        }
    }

    /**
     * The schema of a `JsonElement`, or of one of its subclasses, which holds any JSON of the given [types].
     */
    private fun jsonValueSchema(
        types: Set<JsonType>,
        meta: List<Annotation>,
        path: String,
        nullable: Boolean
    ): JsonSchema {
        meta.requireApplicable("a JSON value", path) { false }
        return JsonSchema {
            // no type at all admits any value, null included
            type = types.ifEmpty { null }?.let { if (nullable) it + JsonType.Null else it }
            common(meta, stringLike = false, path)
        }
    }

    private fun charSchema(
        meta: List<Annotation>,
        path: String,
        nullable: Boolean
    ): JsonSchema {
        meta.requireApplicable("a character", path) { it.isStringContent() }
        return JsonSchema {
            type = types(JsonType.String, nullable)
            common(meta, stringLike = true, path)
            minLength = 1
            maxLength = 1
            stringContent(meta)
        }
    }

    private fun numericSchema(
        type: JsonType,
        meta: List<Annotation>,
        path: String,
        nullable: Boolean
    ): JsonSchema {
        meta.requireApplicable("a number", path) { it is Min || it is Max || it is MultipleOf || it is Format }
        val min = meta.find<Min>()
        val max = meta.find<Max>()
        return JsonSchema {
            this.type = types(type, nullable)
            common(meta, stringLike = false, path)
            format = meta.find<Format>()?.let { SchemaFormat.of(it.value) }
            multipleOf = meta.find<MultipleOf>()?.let { number(it.value, "MultipleOf", path) }
            minimum = min?.takeUnless { it.exclusive }?.let { number(it.value, "Min", path) }
            exclusiveMinimum = min?.takeIf { it.exclusive }?.let { number(it.value, "Min", path) }
            maximum = max?.takeUnless { it.exclusive }?.let { number(it.value, "Max", path) }
            exclusiveMaximum = max?.takeIf { it.exclusive }?.let { number(it.value, "Max", path) }
        }
    }

    private fun enumSchema(
        descriptor: SerialDescriptor,
        meta: List<Annotation>,
        path: String,
        nullable: Boolean
    ): JsonSchema {
        meta.requireApplicable("an enum", path) { false }
        return JsonSchema {
            type = types(JsonType.String, nullable)
            common(meta, stringLike = true, path)
            val names: List<JsonElement> = descriptor.elements().map { JsonPrimitive(it.name) }
            enum = if (nullable) names + JsonNull else names
        }
    }

    private fun arraySchema(
        descriptor: SerialDescriptor,
        meta: List<Annotation>,
        path: String,
        nullable: Boolean
    ): JsonSchema {
        // any other annotation describes the items, and is checked against them
        meta.requireApplicable("a list", path) { !it.isOfMap() }
        return JsonSchema {
            type = types(JsonType.Array, nullable)
            common(meta, stringLike = false, path)
            items = schema(descriptor.elements().single().descriptor, meta.ofItems(), "$path[*]")
            minItems = meta.find<MinItems>()?.let { size(it.value, "MinItems", path) }
            maxItems = meta.find<MaxItems>()?.let { size(it.value, "MaxItems", path) }
            uniqueItems = if (meta.find<UniqueItems>() != null) true else null
        }
    }

    private fun mapSchema(
        descriptor: SerialDescriptor,
        meta: List<Annotation>,
        path: String,
        nullable: Boolean
    ): JsonSchema {
        meta.requireApplicable("a map", path) { !it.isOfArray() }
        return JsonSchema {
            type = types(JsonType.Object, nullable)
            common(meta, stringLike = false, path)
            additionalProperties = schema(descriptor.elements().last().descriptor, meta.ofItems(), "$path[*]")
            val keys = keySchema(descriptor.elements().first().descriptor, path)
            val keyPattern = meta.find<KeyPattern>()?.value
            propertyNames = when {
                keyPattern == null -> keys
                keys == null -> JsonSchema { pattern = keyPattern }
                else -> keys.copy { pattern = keyPattern }
            }
            minProperties = meta.find<MinProperties>()?.let { size(it.value, "MinProperties", path) }
            maxProperties = meta.find<MaxProperties>()?.let { size(it.value, "MaxProperties", path) }
        }
    }

    /**
     * The schema of the keys of a map, or `null` if they are any strings:
     * `Json` encodes a key which is a number, a boolean, or an enum, as a string, and it has to be decoded from it.
     *
     * @param unsigned whether a value class wrapping the type is an unsigned number.
     */
    private fun keySchema(
        descriptor: SerialDescriptor,
        path: String,
        unsigned: Boolean = false
    ): JsonSchema? {
        var d = descriptor
        if (d.kind == CONTEXTUAL) {
            d = @OptIn(ExperimentalSerializationApi::class) config.serializersModule.getContextualDescriptor(d)
                ?: fail("No contextual serializer of '${d.typeName}' is registered in the serializersModule", path)
        }
        if (d.isInline) {
            return keySchema(d.elements().single().descriptor, path, unsigned || d.typeName in UNSIGNED_TYPES)
        }
        return when (d.kind) {
            PrimitiveKind.STRING,
            PrimitiveKind.CHAR,
            PrimitiveKind.FLOAT,
            PrimitiveKind.DOUBLE -> null
            PrimitiveKind.INT,
            PrimitiveKind.LONG,
            PrimitiveKind.SHORT,
            PrimitiveKind.BYTE -> JsonSchema { pattern = if (unsigned) "^[0-9]+$" else "^-?[0-9]+$" }
            PrimitiveKind.BOOLEAN -> JsonSchema { enum("true", "false") }
            SerialKind.ENUM -> JsonSchema { enum = d.elements().map { JsonPrimitive(it.name) } }
            else -> fail(
                "The key of a map must be encoded as a string, which '${d.typeName}' is not: " +
                    "a map of such keys is encoded as an array",
                path
            )
        }
    }

    /**
     * The schema of a class, or a reference to its definition.
     *
     * @param outerMeta the annotations of the property, which describe the reference, while the ones of the class describe its definition.
     */
    private fun structureOrRef(
        descriptor: SerialDescriptor,
        outerMeta: List<Annotation>,
        path: String,
        nullable: Boolean
    ): JsonSchema {
        val key = descriptor.key
        if (path == ROOT) {
            rootKey = key
            return structure(descriptor, outerMeta + descriptor.annotations, path).admitting(nullable)
        }
        if (key == rootKey) {
            return ref("#", outerMeta, path, nullable)
        }
        if (config.inlineRefs) {
            if (key in inProgress) {
                // the class refers to itself, so it has to be defined to be referred
                if (key !in pending) pending += key
                return ref(definitionRef(nameOf(key)), outerMeta, path, nullable)
            }
            inProgress += key
            try {
                return structure(descriptor, outerMeta + descriptor.annotations, path).admitting(nullable)
            } finally {
                inProgress -= key
            }
        }
        val name = nameOf(key)
        if (defined.add(key)) {
            schemas[name] = structure(descriptor, descriptor.annotations, path)
        }
        return ref(definitionRef(name), outerMeta, path, nullable)
    }

    private fun ref(
        ref: String,
        meta: List<Annotation>,
        path: String,
        nullable: Boolean
    ): JsonSchema {
        meta.requireApplicable("an object", path) { false }
        return JsonSchema {
            common(meta, stringLike = false, path)
            if (nullable) {
                anyOf = listOf(JsonSchema { this.ref = ref }, JsonSchema(JsonType.Null))
            } else {
                this.ref = ref
            }
        }
    }

    private fun JsonSchema.admitting(
        nullable: Boolean
    ): JsonSchema = if (nullable) copy {
        type = types(JsonType.Object, true)
        // null is none of the subclasses, so it has to be one of the alternatives to be admitted
        oneOf = oneOf?.let { it + JsonSchema(JsonType.Null) }
    } else this

    /**
     * The schema of a class: an object, or one of the subclasses if the class is polymorphic.
     */
    private fun structure(
        descriptor: SerialDescriptor,
        meta: List<Annotation>,
        path: String
    ): JsonSchema {
        @OptIn(ExperimentalSerializationApi::class)
        val subclasses: List<Pair<String, SerialDescriptor>> = when (descriptor.kind) {
            PolymorphicKind.SEALED -> descriptor.elements().last().descriptor.elements().map {
                it.name to it.descriptor
            }
            PolymorphicKind.OPEN -> config.serializersModule.getPolymorphicDescriptors(descriptor).map {
                it.serialName to it
            }.ifEmpty {
                fail("No subclasses of '${descriptor.typeName}' are registered in the serializersModule", path)
            }
            else -> return objectSchema(descriptor, meta, path)
        }
        meta.requireApplicable("an object", path) { false }
        @OptIn(ExperimentalSerializationApi::class)
        val discriminator = descriptor.annotations.find<JsonClassDiscriminator>()?.discriminator
            ?: config.classDiscriminator
        return JsonSchema(JsonType.Object) {
            common(meta, stringLike = false, path)
            // a subclass is not referred, as its definition would lack the discriminator, which it has only as a subclass
            oneOf = subclasses.map { [name, subclass] ->
                objectSchema(subclass, subclass.annotations, path, discriminator to name)
            }
        }
    }

    private fun objectSchema(
        descriptor: SerialDescriptor,
        meta: List<Annotation>,
        path: String,
        discriminator: Pair<String, String>? = null
    ): JsonSchema {
        meta.requireApplicable("an object", path) { false }
        val props = mutableMapOf<String, Schema>()
        val req = mutableListOf<String>()
        if (discriminator != null) {
            props[discriminator.first] = JsonSchema { const = JsonPrimitive(discriminator.second) }
            req += discriminator.first
        }
        descriptor.elements().forEachIndexed { index, it ->
            @OptIn(ExperimentalSerializationApi::class)
            val name = config.namingStrategy?.serialNameForJson(descriptor, index, it.name) ?: it.name
            props[name] = schema(
                it.descriptor,
                it.annotations,
                "$path.${it.name}",
                allowNull = config.explicitNulls
            )
            if (!it.optional && (config.explicitNulls || !it.descriptor.isNullable)) {
                req += name
            }
        }
        return JsonSchema(JsonType.Object) {
            common(meta, stringLike = false, path)
            properties = props.ifEmpty { null }
            required = req.ifEmpty { null }
            additionalProperties = config.additionalProperties?.let { if (it) Schema.True else Schema.False }
        }
    }

    private fun nameOf(key: SerialDescriptor): String = names.getOrPut(key) {
        val base = config.definitionName(key.typeName)
        var name = base
        var count = 1
        while (!usedNames.add(name)) {
            name = "$base${++count}"
        }
        name
    }

    private fun definitionRef(name: String): String {
        val keyword = if (useDefs) $$"$defs" else "definitions"
        return "#/$keyword/${name.escapeJsonPointer()}"
    }

}

private const val ROOT = "$"

private fun fail(message: String, path: String): Nothing = throw IllegalArgumentException("$message, at $path")

private class Element(
    val name: String,
    val descriptor: SerialDescriptor,
    val annotations: List<Annotation>,
    val optional: Boolean
)

private fun SerialDescriptor.elements(): List<Element> = List(elementsCount) {
    Element(getElementName(it), getElementDescriptor(it), getElementAnnotations(it), isElementOptional(it))
}

/**
 * The serial name without the question mark of a nullable type.
 */
private val SerialDescriptor.typeName: String get() = serialName.trimEnd('?')

/**
 * Identifies the type regardless of its nullability: the descriptors are compared with their type arguments,
 * and the one of a nullable type never equals the one of a non-nullable type.
 */
private val SerialDescriptor.key: SerialDescriptor get() = nullable

private fun types(type: JsonType, nullable: Boolean): Set<JsonType> =
    if (nullable) setOf(type, JsonType.Null) else setOf(type)

private fun JsonSchemaBuilder.common(
    meta: List<Annotation>,
    stringLike: Boolean,
    path: String
) {
    fun value(text: String, annotation: String): JsonElement = if (stringLike) JsonPrimitive(text) else try {
        Json.parseToJsonElement(text).takeIf { it.isJson() }
    } catch (_: SerializationException) {
        null
    } ?: fail("The value of @$annotation is not JSON: '$text'", path)
    title = meta.find<Title>()?.value
    description = meta.find<Description>()?.value
    default = meta.find<Default>()?.let { value(it.value, "Default") }
    examples = meta.find<Examples>()?.values?.map { value(it, "Examples") }
    deprecated = if (meta.find<SchemaDeprecated>() != null) true else null
    readOnly = if (meta.find<ReadOnly>() != null) true else null
    writeOnly = if (meta.find<WriteOnly>() != null) true else null
}

/**
 * Whether the element is one of JSON: the parser accepts also an unquoted text, like `ten`, as a literal.
 */
private fun JsonElement.isJson(): Boolean = when (this) {
    is JsonNull -> true
    is JsonPrimitive -> isString || content == "true" || content == "false" || isNumber(content)
    is JsonArray -> all { it.isJson() }
    is JsonObject -> values.all { it.isJson() }
}

private fun isNumber(literal: String): Boolean = try {
    JsonNumber(literal)
    true
} catch (_: IllegalArgumentException) {
    false
}

private fun JsonSchemaBuilder.stringContent(meta: List<Annotation>) {
    pattern = meta.find<Pattern>()?.value
    format = meta.find<Format>()?.let { SchemaFormat.of(it.value) }
    contentEncoding = meta.find<Encoding>()?.value
    contentMediaType = meta.find<ContentMediaType>()?.value
}

private fun Annotation.isStringContent(): Boolean =
    this is Pattern || this is Format || this is Encoding || this is ContentMediaType

private fun Annotation.isOfArray(): Boolean = this is MinItems || this is MaxItems || this is UniqueItems

private fun Annotation.isOfMap(): Boolean = this is MinProperties || this is MaxProperties || this is KeyPattern

/**
 * A length, or a number of items, which JSON Schema requires to be a non-negative integer.
 */
private fun size(value: Long, annotation: String, path: String): Long =
    if (value >= 0) value else fail("The value of @$annotation is negative: $value", path)

private fun number(literal: String, annotation: String, path: String): JsonNumber =
    if (isNumber(literal)) JsonNumber(literal) else fail("The value of @$annotation is not a JSON number: '$literal'", path)

/**
 * The annotations of an array, or a map, which describe its items:
 * the item annotations, and the ones which do not apply to the array itself, e.g. a [Pattern] of a list of strings.
 */
private fun List<Annotation>.ofItems(): List<Annotation> = mapNotNull {
    when (it) {
        is ItemTitle -> Title(it.value)
        is ItemDescription -> Description(it.value)
        else -> if (it.isOfAnySchema() || it.isOfArray() || it.isOfMap()) null else it
    }
}

private fun Annotation.isOfAnySchema(): Boolean =
    this is Title || this is Description || this is Default || this is Examples || this is SchemaDeprecated ||
        this is ReadOnly || this is WriteOnly

/**
 * The name of an annotation of the `annotation` package, or `null` for any other one.
 */
private fun Annotation.schemaAnnotationName(): String? = when (this) {
    is Title -> "Title"
    is Description -> "Description"
    is Default -> "Default"
    is Examples -> "Examples"
    is SchemaDeprecated -> "SchemaDeprecated"
    is ReadOnly -> "ReadOnly"
    is WriteOnly -> "WriteOnly"
    is MinLength -> "MinLength"
    is MaxLength -> "MaxLength"
    is Pattern -> "Pattern"
    is Format -> "Format"
    is Encoding -> "Encoding"
    is ContentMediaType -> "ContentMediaType"
    is Min -> "Min"
    is Max -> "Max"
    is MultipleOf -> "MultipleOf"
    is ItemTitle -> "ItemTitle"
    is ItemDescription -> "ItemDescription"
    is MinItems -> "MinItems"
    is MaxItems -> "MaxItems"
    is UniqueItems -> "UniqueItems"
    is MinProperties -> "MinProperties"
    is MaxProperties -> "MaxProperties"
    is KeyPattern -> "KeyPattern"
    else -> null
}

/**
 * Fails on an annotation of the `annotation` package which would be silently ignored otherwise.
 */
private inline fun List<Annotation>.requireApplicable(
    what: String,
    path: String,
    applicable: (Annotation) -> Boolean
) {
    forEach {
        val name = it.schemaAnnotationName()
        if (name != null && !it.isOfAnySchema() && !applicable(it)) {
            fail("@$name does not apply to $what", path)
        }
    }
}

private inline fun <reified T : Annotation> List<Annotation>.find(): T? =
    filterIsInstance<T>()
        .firstOrNull()
