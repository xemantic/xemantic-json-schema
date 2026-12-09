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

import com.xemantic.json.schema.annotation.Description
import com.xemantic.json.schema.annotation.Pattern
import kotlinx.serialization.InternalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.buildSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * A monetary amount.
 *
 * It represents a typical use case: a type serialized as a string,
 * which is described in the generated schema by the annotations of the type itself.
 * A real project would back it with a decimal number of the platform, e.g. `java.math.BigDecimal`.
 */
@Pattern("^-?[0-9]+\\.[0-9]{2}?\$")
@Description("A monetary amount")
@Serializable(MoneySerializer::class)
@KeepGeneratedSerializer
class Money(val amount: String) {
    override fun toString(): String = amount
}

object MoneySerializer : KSerializer<Money> {

    // the generated serializer is kept only for its descriptor,
    // which retains the serial name and the annotations of the class
    private val generated = Money.generatedSerializer().descriptor

    @OptIn(InternalSerializationApi::class)
    override val descriptor = buildSerialDescriptor(
        serialName = generated.serialName,
        kind = PrimitiveKind.STRING
    ) {
        annotations = generated.annotations
    }

    override fun serialize(encoder: Encoder, value: Money) {
        encoder.encodeString(value.amount)
    }

    override fun deserialize(
        decoder: Decoder
    ): Money = Money(decoder.decodeString())

}
