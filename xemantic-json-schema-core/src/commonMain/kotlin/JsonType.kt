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
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * A JSON type, as named by the `type` keyword of a [JsonSchema].
 *
 * A name this library does not know, e.g. one of a future specification,
 * is kept as an [Unknown] type, so that a decoded schema is encoded back unchanged.
 *
 * @property name the name of this type, as written in a schema, e.g. `string`.
 */
@Serializable(with = JsonTypeSerializer::class)
public sealed class JsonType(public val name: kotlin.String) {

    public data object Object : JsonType("object")

    public data object Array : JsonType("array")

    public data object String : JsonType("string")

    public data object Number : JsonType("number")

    public data object Integer : JsonType("integer")

    public data object Boolean : JsonType("boolean")

    public data object Null : JsonType("null")

    /**
     * A JSON type of a name this library does not know.
     *
     * It can be obtained only with [JsonType.of], so a known name never becomes an unknown type.
     */
    public class Unknown internal constructor(name: kotlin.String) : JsonType(name) {

        override fun equals(other: Any?): kotlin.Boolean = other is Unknown && other.name == name

        override fun hashCode(): Int = name.hashCode()

    }

    final override fun toString(): kotlin.String = name

    public companion object {

        /**
         * The JSON type of the given [name], or an [Unknown] one if the name is not known.
         */
        // a `when`, not a list of the objects: on the JVM such a list, built while
        // the first object initializes its superclass, would hold `null` in its place
        public fun of(name: kotlin.String): JsonType = when (name) {
            "object" -> Object
            "array" -> Array
            "string" -> String
            "number" -> Number
            "integer" -> Integer
            "boolean" -> Boolean
            "null" -> Null
            else -> Unknown(name)
        }

    }

}

internal object JsonTypeSerializer : KSerializer<JsonType> {

    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor(
        serialName = "com.xemantic.json.schema.JsonType",
        kind = PrimitiveKind.STRING
    )

    override fun serialize(encoder: Encoder, value: JsonType) {
        encoder.encodeString(value.name)
    }

    @OptIn(InternalJsonSchemaApi::class)
    override fun deserialize(decoder: Decoder): JsonType = JsonType.of(
        StrictStringSerializer.deserialize(decoder)
    )

}
