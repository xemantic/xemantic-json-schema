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

package com.xemantic.json.schema.serialization

import com.xemantic.json.schema.annotation.Description
import com.xemantic.json.schema.annotation.Pattern
import kotlinx.serialization.InternalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.math.BigDecimal

/**
 * A serializer of the `java.math.BigDecimal`.
 *
 * It adds 2 standard annotations:
 * ```
 * @Description("A decimal number")
 * @Pattern("^-?\\d+(\\.\\d+)?$")
 * class BigDecimal
 * ```
 *
 * This serializer can be applied conveniently by putting:
 * ```
 * @file:UseSerializers(BigDecimalSerializer::class)`
 * ```
 * at the top of the file containing classes with [BigDecimal] fields.
 *
 * Note: the serializer will encode any [BigDecimal] value as
 * a plain decimal number string, and expect such a string when decoding:
 * a string which does not match the [Pattern.DECIMAL_REGEX] of the schema,
 * like `1e5`, fails with a [SerializationException].
 *
 * The scale of the number is kept, so `1.10` is decoded as `1.10`, not as `1.1`.
 * Only a negative scale cannot be written without an exponent: `1E+3` is encoded as `1000`.
 */
public object BigDecimalSerializer : KSerializer<BigDecimal> {

    @OptIn(InternalSerializationApi::class)
    public override val descriptor: SerialDescriptor = buildSerialDescriptor(
        serialName = "java.math.BigDecimal",
        kind = PrimitiveKind.STRING
    ) {
        annotations = listOf(
            Description("A decimal number"),
            Pattern.DECIMAL
        )
    }

    override fun serialize(encoder: Encoder, value: BigDecimal) {
        encoder.encodeString(value.toPlainString())
    }

    override fun deserialize(
        decoder: Decoder
    ): BigDecimal {
        val text = decoder.decodeString()
        // BigDecimal itself accepts more than the pattern of the schema, e.g. an exponent
        if (!decimal.matches(text)) throw SerializationException("Not a decimal number: '$text'")
        return BigDecimal(text)
    }

    private val decimal = Regex(Pattern.DECIMAL_REGEX)

}
