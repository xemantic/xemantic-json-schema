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

package com.xemantic.json.schema.test

import com.xemantic.json.schema.annotation.Pattern
import kotlinx.serialization.InternalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.buildSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * A stand-in for a multiplatform decimal number, like the one of a big number library.
 */
class Decimal(val value: String)

/**
 * A type of another library cannot be annotated, so the annotations describing it in the generated schema
 * are added by a serializer of our own, which the typealias applies wherever the type is used.
 */
typealias BigDecimal = @Serializable(BigDecimalSerializer::class) Decimal

object BigDecimalSerializer : KSerializer<Decimal> {

    @OptIn(InternalSerializationApi::class)
    override val descriptor = buildSerialDescriptor(
        serialName = "BigDecimal",
        kind = PrimitiveKind.STRING
    ) {
        annotations = listOf(Pattern.DECIMAL)
    }

    override fun serialize(encoder: Encoder, value: Decimal) {
        encoder.encodeString(value.value)
    }

    override fun deserialize(decoder: Decoder): Decimal = Decimal(decoder.decodeString())

}
