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

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonUnquotedLiteral
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.longOrNull

/*
 * Every object of this model is read and written by an ObjectCodec: a table of its keywords.
 * Decoding is lenient: a keyword whose value does not fit its declared type
 * is kept, together with the undeclared keywords, in `unknownProperties`,
 * so that decoding never fails on a JSON object, and encoding gives the decoded object back.
 * The primitive serializers below are strict on purpose (e.g. "5" is not a Long),
 * so that a value of a wrong JSON type is kept as it was, instead of being coerced.
 *
 * The machinery is public, as an InternalJsonSchemaApi, to be shared with the models built on top of this one.
 */

/**
 * A keyword of an object of type [T], built with a builder of type [B], having a value of type [V].
 */
@InternalJsonSchemaApi
public class Keyword<T : Any, B, V : Any>(
    public val name: String,
    private val serializer: KSerializer<V>,
    private val get: (T) -> V?,
    private val set: B.(V) -> Unit
) {

    public fun encode(json: Json, value: T): JsonElement? = get(value)?.let {
        json.encodeToJsonElement(serializer, it)
    }

    /**
     * Whether the [value] holds this keyword.
     */
    public fun isSet(value: T): Boolean = get(value) != null

    /**
     * Decodes the [element] and sets it on the [builder], returning `false` if the element is not a valid value.
     */
    public fun decodeInto(json: Json, element: JsonElement, builder: B): Boolean {
        val value = try {
            json.decodeFromJsonElement(serializer, element)
        } catch (_: SerializationException) {
            return false
        } catch (_: IllegalArgumentException) {
            return false
        }
        builder.set(value)
        return true
    }

    /**
     * The reason why the [element] is not a valid value of this keyword, or `null` if it is.
     */
    public fun decodingError(json: Json, element: JsonElement): String? = decodingError(serializer, element, json)

}

/**
 * The reason why the [element] cannot be decoded by the [serializer], or `null` if it can.
 */
internal fun decodingError(serializer: KSerializer<*>, element: JsonElement, json: Json = Json): String? = try {
    val _ = json.decodeFromJsonElement(serializer, element)
    null
} catch (e: IllegalArgumentException) {
    // a SerializationException, or a requirement of the decoded value
    e.message?.lineSequence()?.first() ?: "invalid value"
}

/**
 * The table of the keywords of an object of type [T], built with a builder of type [B].
 */
@InternalJsonSchemaApi
public class ObjectCodec<T : Any, B>(
    private val name: String,
    private val keywords: List<Keyword<T, B, *>>,
    private val build: (B.() -> Unit) -> T,
    private val extensions: (T) -> Map<String, JsonElement>?,
    private val unknownProperties: (T) -> Map<String, JsonElement>?,
    private val setExtensions: B.(Map<String, JsonElement>?) -> Unit,
    private val setUnknownProperties: B.(Map<String, JsonElement>?) -> Unit
) {

    private val keywordsByName = keywords.associateBy { it.name }

    private val keywordsByNormalizedName = keywords.associate { normalize(it.name) to it.name }

    public fun keyword(name: String): Keyword<T, B, *>? = keywordsByName[name]

    /**
     * Fails if the [extensions] and the [unknownProperties] of the [value] hold what an encoded object would not give back when decoded:
     * an extension not starting with `x-`, an unknown property starting with it,
     * or an unknown property of the name of a keyword the value holds, which would be dropped.
     *
     * @throws IllegalArgumentException naming the first such key.
     */
    public fun requireLossless(value: T) {
        extensions(value)?.keys?.forEach {
            require(it.startsWith("x-")) { "The extension '$it' of $name does not start with 'x-': it belongs in unknownProperties" }
        }
        unknownProperties(value)?.keys?.forEach {
            require(!it.startsWith("x-")) { "The unknown property '$it' of $name starts with 'x-': it belongs in extensions" }
            require(keywordsByName[it]?.isSet(value) != true) {
                "The unknown property '$it' of $name is also set as a keyword, and only one of them can be encoded"
            }
        }
    }

    /**
     * The declared keyword the [name] is a likely misspelling of, e.g. `minItems` for `min_items`.
     */
    public fun similarKeyword(name: String): String? = keywordsByNormalizedName[normalize(name)]?.takeIf { it != name }

    public fun encode(json: Json, value: T): JsonObject = JsonObject(buildMap {
        keywords.forEach { keyword ->
            keyword.encode(json, value)?.let { put(keyword.name, it) }
        }
        // a declared keyword takes precedence over an undeclared one of the same name
        extensions(value)?.forEach { [key, element] -> if (key !in this) put(key, element.keepingNumbers()) }
        unknownProperties(value)?.forEach { [key, element] -> if (key !in this) put(key, element.keepingNumbers()) }
    })

    public fun decode(json: Json, element: JsonObject): T {
        val extensions = LinkedHashMap<String, JsonElement>()
        val unknownProperties = LinkedHashMap<String, JsonElement>()
        return try {
            build {
                element.forEach { (key, value) ->
                    val keyword = keywordsByName[key]
                    when {
                        keyword != null -> if (!keyword.decodeInto(json, value, this)) unknownProperties[key] = value
                        key.startsWith("x-") -> extensions[key] = value
                        else -> unknownProperties[key] = value
                    }
                }
                setExtensions(extensions.ifEmpty { null })
                setUnknownProperties(unknownProperties.ifEmpty { null })
            }
        } catch (e: IllegalArgumentException) {
            // e.g. a missing required property
            throw SerializationException("Cannot decode $name: ${e.message}", e)
        }
    }

    private fun normalize(name: String): String = name.filter { it.isLetterOrDigit() }.lowercase()

}

/**
 * The serializer of an object read and written by an [ObjectCodec].
 */
@InternalJsonSchemaApi
public abstract class ObjectCodecSerializer<T : Any>(
    private val name: String,
    serialName: String = "com.xemantic.json.schema.$name"
) : KSerializer<T> {

    public abstract val codec: ObjectCodec<T, *>

    override val descriptor: SerialDescriptor = SerialDescriptor(
        serialName = serialName,
        original = JsonObject.serializer().descriptor
    )

    override fun serialize(encoder: Encoder, value: T) {
        val output = encoder.asJsonEncoder()
        output.encodeJsonElement(codec.encode(output.json, value))
    }

    override fun deserialize(decoder: Decoder): T {
        val input = decoder.asJsonDecoder()
        val element = input.decodeJsonElement()
        if (element !is JsonObject) throw SerializationException(
            "$name has to be a JSON object, but was: $element"
        )
        return codec.decode(input.json, element)
    }

}

internal object SchemaSerializer : KSerializer<Schema> {

    override val descriptor: SerialDescriptor = SerialDescriptor(
        serialName = "com.xemantic.json.schema.Schema",
        original = JsonElement.serializer().descriptor
    )

    override fun serialize(encoder: Encoder, value: Schema) {
        when (value) {
            Schema.True -> encoder.asJsonEncoder().encodeJsonElement(JsonPrimitive(true))
            Schema.False -> encoder.asJsonEncoder().encodeJsonElement(JsonPrimitive(false))
            is JsonSchema -> encoder.encodeSerializableValue(JsonSchemaSerializer, value)
        }
    }

    override fun deserialize(decoder: Decoder): Schema {
        val input = decoder.asJsonDecoder()
        val element = input.decodeJsonElement()
        if (element is JsonObject) {
            return input.json.decodeFromJsonElement(JsonSchemaSerializer, element)
        }
        return when (element.asBooleanOrNull()) {
            true -> Schema.True
            false -> Schema.False
            null -> throw SerializationException(
                "A schema has to be a JSON object or a boolean, but was: $element"
            )
        }
    }

}

internal object JsonSchemaSerializer : ObjectCodecSerializer<JsonSchema>("JsonSchema") {
    override val codec: ObjectCodec<JsonSchema, JsonSchemaBuilder> by lazy { jsonSchemaCodec() }
}

private fun jsonSchemaCodec(): ObjectCodec<JsonSchema, JsonSchemaBuilder> {

    fun <V : Any> keyword(
        name: String,
        serializer: KSerializer<V>,
        get: (JsonSchema) -> V?,
        set: JsonSchemaBuilder.(V) -> Unit
    ) = Keyword(name, serializer, get, set)

    val element = JsonValueSerializer
    val schema = SchemaSerializer

    return ObjectCodec(
        name = "JsonSchema",
        keywords = listOf(
            // core
            keyword($$"$schema", StrictStringSerializer, JsonSchema::schema) { this.schema = it },
            keyword($$"$id", StrictStringSerializer, JsonSchema::id) { id = it },
            keyword($$"$anchor", StrictStringSerializer, JsonSchema::anchor) { anchor = it },
            keyword($$"$dynamicAnchor", StrictStringSerializer, JsonSchema::dynamicAnchor) { dynamicAnchor = it },
            keyword($$"$ref", StrictStringSerializer, JsonSchema::ref) { ref = it },
            keyword($$"$dynamicRef", StrictStringSerializer, JsonSchema::dynamicRef) { dynamicRef = it },
            keyword($$"$vocabulary", BooleanMapSerializer, JsonSchema::vocabulary) { vocabulary = it },
            keyword($$"$comment", StrictStringSerializer, JsonSchema::comment) { comment = it },
            // validation of any instance, and meta-data
            keyword("type", TypeSerializer, JsonSchema::type) { type = it },
            keyword("format", SchemaFormatSerializer, JsonSchema::format) { format = it },
            keyword("title", StrictStringSerializer, JsonSchema::title) { title = it },
            keyword("description", StrictStringSerializer, JsonSchema::description) { description = it },
            keyword("enum", ListSerializer(element), JsonSchema::enum) { enum = it },
            keyword("const", element, JsonSchema::const) { const = it },
            keyword("default", element, JsonSchema::default) { default = it },
            keyword("deprecated", StrictBooleanSerializer, JsonSchema::deprecated) { deprecated = it },
            keyword("readOnly", StrictBooleanSerializer, JsonSchema::readOnly) { readOnly = it },
            keyword("writeOnly", StrictBooleanSerializer, JsonSchema::writeOnly) { writeOnly = it },
            keyword("examples", ListSerializer(element), JsonSchema::examples) { examples = it },
            // numbers
            keyword("multipleOf", JsonNumberSerializer, JsonSchema::multipleOf) { multipleOf = it },
            keyword("minimum", JsonNumberSerializer, JsonSchema::minimum) { minimum = it },
            keyword("exclusiveMinimum", JsonNumberSerializer, JsonSchema::exclusiveMinimum) { exclusiveMinimum = it },
            keyword("maximum", JsonNumberSerializer, JsonSchema::maximum) { maximum = it },
            keyword("exclusiveMaximum", JsonNumberSerializer, JsonSchema::exclusiveMaximum) { exclusiveMaximum = it },
            // strings
            keyword("minLength", StrictLongSerializer, JsonSchema::minLength) { minLength = it },
            keyword("maxLength", StrictLongSerializer, JsonSchema::maxLength) { maxLength = it },
            keyword("pattern", StrictStringSerializer, JsonSchema::pattern) { pattern = it },
            keyword("contentEncoding", StrictStringSerializer, JsonSchema::contentEncoding) { contentEncoding = it },
            keyword("contentMediaType", StrictStringSerializer, JsonSchema::contentMediaType) { contentMediaType = it },
            keyword("contentSchema", schema, JsonSchema::contentSchema) { contentSchema = it },
            // objects
            keyword("properties", SchemaMapSerializer, JsonSchema::properties) { properties = it },
            keyword("patternProperties", SchemaMapSerializer, JsonSchema::patternProperties) { patternProperties = it },
            keyword("additionalProperties", schema, JsonSchema::additionalProperties) { additionalProperties = it },
            keyword("propertyNames", schema, JsonSchema::propertyNames) { propertyNames = it },
            keyword("unevaluatedProperties", schema, JsonSchema::unevaluatedProperties) { unevaluatedProperties = it },
            keyword("required", StringListSerializer, JsonSchema::required) { required = it },
            keyword("dependentRequired", StringListMapSerializer, JsonSchema::dependentRequired) { dependentRequired = it },
            keyword("dependentSchemas", SchemaMapSerializer, JsonSchema::dependentSchemas) { dependentSchemas = it },
            keyword("minProperties", StrictLongSerializer, JsonSchema::minProperties) { minProperties = it },
            keyword("maxProperties", StrictLongSerializer, JsonSchema::maxProperties) { maxProperties = it },
            // arrays
            keyword("prefixItems", SchemaListSerializer, JsonSchema::prefixItems) { prefixItems = it },
            keyword("items", schema, JsonSchema::items) { items = it },
            keyword("contains", schema, JsonSchema::contains) { contains = it },
            keyword("unevaluatedItems", schema, JsonSchema::unevaluatedItems) { unevaluatedItems = it },
            keyword("minItems", StrictLongSerializer, JsonSchema::minItems) { minItems = it },
            keyword("maxItems", StrictLongSerializer, JsonSchema::maxItems) { maxItems = it },
            keyword("uniqueItems", StrictBooleanSerializer, JsonSchema::uniqueItems) { uniqueItems = it },
            keyword("minContains", StrictLongSerializer, JsonSchema::minContains) { minContains = it },
            keyword("maxContains", StrictLongSerializer, JsonSchema::maxContains) { maxContains = it },
            // applicators
            keyword("allOf", SchemaListSerializer, JsonSchema::allOf) { allOf = it },
            keyword("anyOf", SchemaListSerializer, JsonSchema::anyOf) { anyOf = it },
            keyword("oneOf", SchemaListSerializer, JsonSchema::oneOf) { oneOf = it },
            keyword("not", schema, JsonSchema::not) { not = it },
            keyword("if", schema, JsonSchema::ifSchema) { ifSchema = it },
            keyword("then", schema, JsonSchema::thenSchema) { thenSchema = it },
            keyword("else", schema, JsonSchema::elseSchema) { elseSchema = it },
            // definitions last, as they are usually the longest
            keyword($$"$defs", SchemaMapSerializer, JsonSchema::defs) { defs = it },
            keyword("definitions", SchemaMapSerializer, JsonSchema::definitions) { definitions = it }
        ),
        build = { block -> JsonSchema(block) },
        extensions = JsonSchema::extensions,
        unknownProperties = JsonSchema::unknownProperties,
        setExtensions = { extensions = it },
        setUnknownProperties = { unknownProperties = it }
    )
}

/**
 * A JSON value, like the one of `const` or `default`, encoded with its numbers as written.
 */
@InternalJsonSchemaApi
public object JsonValueSerializer : KSerializer<JsonElement> {

    override val descriptor: SerialDescriptor = SerialDescriptor(
        serialName = "com.xemantic.json.schema.JsonValue",
        original = JsonElement.serializer().descriptor
    )

    override fun serialize(encoder: Encoder, value: JsonElement) {
        encoder.asJsonEncoder().encodeJsonElement(value.keepingNumbers())
    }

    override fun deserialize(decoder: Decoder): JsonElement = decoder.asJsonDecoder().decodeJsonElement()

}

/**
 * This element with its number literals turned into unquoted ones.
 *
 * kotlinx.serialization encodes a decoded number literal by its parsed value,
 * so, e.g., `1e-9` would become `1.0E-9` on the JVM, and `1.0` would become `1` on JS,
 * while an unquoted literal is written exactly as it is.
 */
@InternalJsonSchemaApi
public fun JsonElement.keepingNumbers(): JsonElement = when (this) {
    is JsonObject -> JsonObject(mapValues { [_, value] -> value.keepingNumbers() })
    is JsonArray -> JsonArray(map { it.keepingNumbers() })
    is JsonPrimitive -> if (isString || this == JsonNull || asBooleanOrNull() != null) this else {
        JsonUnquotedLiteral(content)
    }
}

/**
 * The `type` keyword: a single type is a string, more of them an array.
 */
internal object TypeSerializer : KSerializer<Set<JsonType>> {

    private val listSerializer = ListSerializer(JsonType.serializer())

    override val descriptor: SerialDescriptor = SerialDescriptor(
        serialName = "com.xemantic.json.schema.Type",
        original = JsonElement.serializer().descriptor
    )

    override fun serialize(encoder: Encoder, value: Set<JsonType>) {
        if (value.size == 1) {
            encoder.encodeSerializableValue(JsonType.serializer(), value.single())
        } else {
            encoder.encodeSerializableValue(listSerializer, value.toList())
        }
    }

    override fun deserialize(decoder: Decoder): Set<JsonType> {
        val input = decoder.asJsonDecoder()
        return when (val element = input.decodeJsonElement()) {
            is JsonArray -> {
                if (element.isEmpty()) throw SerializationException(
                    "The types cannot be empty"
                )
                val types = input.json.decodeFromJsonElement(listSerializer, element)
                // a set would silently drop the duplicates, and the encoded schema would differ
                if (types.size != types.toSet().size) throw SerializationException(
                    "The types have to be unique, but were: $element"
                )
                types.toSet()
            }
            else -> setOf(input.json.decodeFromJsonElement(JsonType.serializer(), element))
        }
    }

}

internal object JsonNumberSerializer : KSerializer<JsonNumber> {

    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor(
        serialName = "com.xemantic.json.schema.JsonNumber",
        kind = PrimitiveKind.DOUBLE
    )

    override fun serialize(encoder: Encoder, value: JsonNumber) {
        encoder.asJsonEncoder().encodeJsonElement(
            JsonUnquotedLiteral(value.literal)
        )
    }

    override fun deserialize(decoder: Decoder): JsonNumber {
        val element = decoder.asJsonDecoder().decodeJsonElement()
        if (element !is JsonPrimitive || element.isString || element.asBooleanOrNull() != null || element.content == "null") {
            throw SerializationException("Expected a JSON number, but was: $element")
        }
        return JsonNumber(element.content)
    }

}

@InternalJsonSchemaApi
public object StrictStringSerializer : KSerializer<String> {

    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor(
        serialName = "com.xemantic.json.schema.String",
        kind = PrimitiveKind.STRING
    )

    override fun serialize(encoder: Encoder, value: String) {
        encoder.encodeString(value)
    }

    override fun deserialize(decoder: Decoder): String {
        val element = decoder.asJsonDecoder().decodeJsonElement()
        if (element !is JsonPrimitive || !element.isString) throw SerializationException(
            "Expected a JSON string, but was: $element"
        )
        return element.content
    }

}

@InternalJsonSchemaApi
public object StrictBooleanSerializer : KSerializer<Boolean> {

    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor(
        serialName = "com.xemantic.json.schema.Boolean",
        kind = PrimitiveKind.BOOLEAN
    )

    override fun serialize(encoder: Encoder, value: Boolean) {
        encoder.encodeBoolean(value)
    }

    override fun deserialize(decoder: Decoder): Boolean = decoder.asJsonDecoder().decodeJsonElement()
        .asBooleanOrNull() ?: throw SerializationException("Expected a JSON boolean")

}

@InternalJsonSchemaApi
public object StrictLongSerializer : KSerializer<Long> {

    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor(
        serialName = "com.xemantic.json.schema.Long",
        kind = PrimitiveKind.LONG
    )

    override fun serialize(encoder: Encoder, value: Long) {
        encoder.encodeLong(value)
    }

    override fun deserialize(decoder: Decoder): Long {
        val element = decoder.asJsonDecoder().decodeJsonElement()
        val value = (element as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull
        // the literal has to be the canonical form of the value, e.g. not "1.0" or "-0"
        if (value == null || value.toString() != element.content) throw SerializationException(
            "Expected an integer, but was: $element"
        )
        return value
    }

}

private val StringListSerializer = ListSerializer(StrictStringSerializer)

private val BooleanMapSerializer = MapSerializer(String.serializer(), StrictBooleanSerializer)

private val StringListMapSerializer = MapSerializer(String.serializer(), StringListSerializer)

private val SchemaListSerializer = ListSerializer(SchemaSerializer)

private val SchemaMapSerializer = MapSerializer(String.serializer(), SchemaSerializer)

/**
 * This element as a boolean, or `null` if it is not a JSON boolean (e.g. the string `"true"`).
 */
@InternalJsonSchemaApi
public fun JsonElement.asBooleanOrNull(): Boolean? =
    (this as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull

@InternalJsonSchemaApi
public fun Decoder.asJsonDecoder(): JsonDecoder = this as? JsonDecoder ?: throw SerializationException(
    "This model can be decoded only from JSON, but the decoder was: ${this::class.simpleName}"
)

@InternalJsonSchemaApi
public fun Encoder.asJsonEncoder(): JsonEncoder = this as? JsonEncoder ?: throw SerializationException(
    "This model can be encoded only to JSON, but the encoder was: ${this::class.simpleName}"
)

private val toStringJson = Json {
    prettyPrint = true
    prettyPrintIndent = "  "
}

internal fun Schema.toJsonString(): String = toStringJson.encodeToString(SchemaSerializer, this)

/**
 * The codec, exposed for [diagnostics].
 */
internal val jsonSchemaKeywords: ObjectCodec<JsonSchema, *> get() = JsonSchemaSerializer.codec
