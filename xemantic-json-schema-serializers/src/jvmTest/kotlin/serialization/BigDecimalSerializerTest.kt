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

import com.xemantic.kotlin.test.assert
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertFailsWith

class BigDecimalSerializerTest {

    @Test
    fun `should encode a decimal number as a plain string keeping its scale`() {
        // given
        val numbers = listOf("1.10", "100", "-0.5", "0.000000001", "1E+3").map { BigDecimal(it) }

        // when
        val encoded = numbers.map { Json.encodeToString(BigDecimalSerializer, it) }

        // then
        assert(encoded == listOf("\"1.10\"", "\"100\"", "\"-0.5\"", "\"0.000000001\"", "\"1000\""))
    }

    @Test
    fun `should decode the number it encoded as an equal one`() {
        // given
        val number = BigDecimal("1.10")

        // when
        val decoded = Json.decodeFromString(BigDecimalSerializer, Json.encodeToString(BigDecimalSerializer, number))

        // then
        assert(decoded == number) // BigDecimal equality compares also the scale
    }

    @Test
    fun `should encode only strings matching the pattern of its schema`() {
        // given
        val numbers = listOf("1.10", "-100", "1E+3", "1E-9", "0").map { BigDecimal(it) }
        val pattern = Regex(com.xemantic.json.schema.annotation.Pattern.DECIMAL_REGEX)

        // when
        val mismatched = numbers.map { Json.encodeToString(BigDecimalSerializer, it).trim('"') }.filterNot { pattern.matches(it) }

        // then
        assert(mismatched.isEmpty())
    }

    @Test
    fun `should not decode a string which does not match the pattern of its schema`() {
        // given
        val texts = listOf("1e5", "+1", ".5", "1.", "0x10", "", " 1", "1\n")

        // when
        val failures = texts.map {
            assertFailsWith<SerializationException> {
                Json.decodeFromString(BigDecimalSerializer, Json.encodeToString(it))
            }.message
        }

        // then
        assert(failures.first() == "Not a decimal number: '1e5'")
        assert(failures.size == texts.size)
    }

}
