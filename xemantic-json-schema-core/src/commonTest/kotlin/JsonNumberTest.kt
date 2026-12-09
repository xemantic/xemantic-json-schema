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

import com.xemantic.kotlin.test.assert
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.should
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlin.test.Test
import kotlin.test.assertFailsWith

class JsonNumberTest {

    // the literals which a platform's number formatting would rewrite, e.g. `1.0` as `1` on JS
    private val literals = listOf(
        "0",
        "-0",
        "42",
        "-1.5",
        "1.0",
        "1.50",
        "1e-9",
        "1E+2",
        "-2.5e10",
        "-9223372036854776000",
        "100000000000000000000000"
    )

    @Test
    fun `should keep the literal as written`() {
        // when
        val numbers = literals.map { JsonNumber(it) }

        // then
        numbers should {
            have(map { it.literal } == literals)
            have(map { it.toString() } == literals)
        }
    }

    @Test
    fun `should reject a literal which is not a JSON number`() {
        listOf("01", "1.", ".5", "+1", "-", "1e", "1e+", "0x1F", "NaN", "Infinity", " 1", "1 ", "").forEach { literal ->
            assertFailsWith<IllegalArgumentException> {
                JsonNumber(literal)
            } should {
                have(message == "Not a JSON number: '$literal'")
            }
        }
    }

    @Test
    fun `should reject a literal with a line terminator around a JSON number`() {
        // java.util.regex matches $ also before a final line terminator
        listOf("1\n", "1\r\n", "1\r", "\n1", "1\n2").forEach { literal ->
            // when
            val exception = assertFailsWith<IllegalArgumentException> {
                JsonNumber(literal)
            }

            // then
            assert(exception.message == "Not a JSON number: '$literal'")
        }
    }

    @Test
    fun `should accept a very long literal`() {
        // given
        // a regex repeating a group overflows the stack of java.util.regex on input like this, see CLAUDE.md
        val digits = "1".repeat(100_000)
        val literals = listOf(digits, "-$digits", "0.$digits", "1e$digits", "$digits.${digits}E-$digits")

        // when
        val numbers = literals.map { JsonNumber(it) }

        // then
        assert(numbers.map { it.literal } == literals)
    }

    @Test
    fun `should reject a very long literal which is not a JSON number`() {
        // given
        val digits = "1".repeat(100_000)

        listOf("${digits}x", "0$digits", "$digits.", "$digits.${digits}e").forEach { literal ->
            // when
            val exception = assertFailsWith<IllegalArgumentException> {
                JsonNumber(literal)
            }

            // then
            assert(exception.message == "Not a JSON number: '$literal'")
        }
    }

    @Test
    fun `should create a JSON number of an Int`() {
        // when
        val numbers = listOf(0, 42, -7, Int.MIN_VALUE, Int.MAX_VALUE).map { JsonNumber(it) }

        // then
        assert(numbers.map { it.literal } == listOf("0", "42", "-7", "-2147483648", "2147483647"))
    }

    @Test
    fun `should create a JSON number of a Long`() {
        // when
        val numbers = listOf(0L, Long.MIN_VALUE, Long.MAX_VALUE).map { JsonNumber(it) }

        // then
        assert(numbers.map { it.literal } == listOf("0", "-9223372036854775808", "9223372036854775807"))
    }

    @Test
    fun `should create a JSON number of a Double`() {
        // given
        val values = listOf(1.5, -0.25, 0.1, 1e-9, 1e21, Double.MAX_VALUE, Double.MIN_VALUE)

        // when
        val numbers = values.map { JsonNumber(it) }

        // then
        assert(numbers.map { it.toDouble() } == values)
        assert(JsonNumber(1.5).literal == "1.5")
    }

    @Test
    fun `should create the same literal of a Double on every platform`() {
        // when
        val literals = listOf(
            1.0, -1.0, 0.0, 1.5, 0.1, 100.0, 1234567.0, 0.001, 123.456,
            1e7, 1e-5, 1.5e-4, 1e21, 1.234e10, -2.5e-7
        ).map { JsonNumber(it).literal }

        // then
        assert(
            literals == listOf(
                "1.0", "-1.0", "0.0", "1.5", "0.1", "100.0", "1234567.0", "0.001", "123.456",
                "1.0E7", "1.0E-5", "1.5E-4", "1.0E21", "1.234E10", "-2.5E-7"
            )
        )
    }

    @Test
    fun `should create equal JSON numbers of a Double and of its literal`() {
        assert(JsonNumber(1.0) == JsonNumber("1.0"))
    }

    @Test
    fun `should reject a Double which is not finite`() {
        listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY).forEach { value ->
            // when
            val exception = assertFailsWith<IllegalArgumentException> {
                JsonNumber(value)
            }

            // then
            assert(exception.message == "A JSON number has to be finite, but was: $value")
        }
    }

    @Test
    fun `should tell JSON numbers apart by their literal`() {
        assert(JsonNumber("1") == JsonNumber(1))
        assert(JsonNumber(1L) == JsonNumber(1))
        assert(JsonNumber("1") != JsonNumber("1.0"))
        assert(JsonNumber("100") != JsonNumber("1e2"))
        assert(JsonNumber("0") != JsonNumber("-0"))
    }

    @Test
    fun `should convert to Double`() {
        // when
        val values = listOf("0", "42", "-1.5", "1.0", "1e-9", "1E+2").associateWith { JsonNumber(it).toDouble() }

        // then
        assert(values == mapOf("0" to 0.0, "42" to 42.0, "-1.5" to -1.5, "1.0" to 1.0, "1e-9" to 1e-9, "1E+2" to 100.0))
    }

    @Test
    fun `should convert to the nearest Double losing precision`() {
        // then
        assert(JsonNumber("9007199254740993").toDouble() == 9007199254740992.0)
        assert(JsonNumber("0.1").toDouble() == 0.1)
        assert(JsonNumber("-9223372036854776000").toDouble() == Long.MIN_VALUE.toDouble())
    }

    @Test
    fun `should convert to an infinite Double when exceeding its range`() {
        // then
        assert(JsonNumber("1e400").toDouble() == Double.POSITIVE_INFINITY)
        assert(JsonNumber("-1e400").toDouble() == Double.NEGATIVE_INFINITY)
    }

    @Test
    fun `should convert to zero when too small for a Double`() {
        // then
        assert(JsonNumber("1e-400").toDouble() == 0.0)
    }

    @Test
    fun `should convert to Long when written as an integer in its range`() {
        // when
        val values = listOf("0", "-0", "42", "-9223372036854775808", "9223372036854775807")
            .associateWith { JsonNumber(it).toLongOrNull() }

        // then
        assert(values == mapOf("0" to 0L, "-0" to 0L, "42" to 42L, "-9223372036854775808" to Long.MIN_VALUE, "9223372036854775807" to Long.MAX_VALUE))
    }

    @Test
    fun `should not convert to Long when not written as an integer in its range`() {
        // when
        val values = listOf("1.0", "1e2", "1E+2", "9223372036854775808", "-9223372036854776000")
            .map { JsonNumber(it).toLongOrNull() }

        // then
        assert(values.all { it == null })
    }

    @Test
    fun `should convert to Int when written as an integer in its range`() {
        // when
        val values = listOf("0", "42", "-2147483648", "2147483647").associateWith { JsonNumber(it).toIntOrNull() }

        // then
        assert(values == mapOf("0" to 0, "42" to 42, "-2147483648" to Int.MIN_VALUE, "2147483647" to Int.MAX_VALUE))
    }

    @Test
    fun `should not convert to Int when not written as an integer in its range`() {
        // when
        val values = listOf("1.0", "1e2", "2147483648", "-2147483649").map { JsonNumber(it).toIntOrNull() }

        // then
        assert(values.all { it == null })
    }

    @Test
    fun `should encode the literal as written`() {
        // when
        val encoded = literals.map { Json.encodeToString(JsonNumber(it)) }

        // then
        assert(encoded == literals)
    }

    @Test
    fun `should decode the literal as written`() {
        // when
        val decoded = literals.map { Json.decodeFromString<JsonNumber>(it) }

        // then
        assert(decoded == literals.map { JsonNumber(it) })
    }

    @Test
    fun `should round trip JSON numbers in a collection`() {
        // given
        val json = """{"a":[1.0,1e-9],"b":[-0]}"""

        // when
        val decoded = Json.decodeFromString<Map<String, List<JsonNumber>>>(json)

        // then
        assert(decoded == mapOf("a" to listOf(JsonNumber("1.0"), JsonNumber("1e-9")), "b" to listOf(JsonNumber("-0"))))
        assert(Json.encodeToString(decoded) == json)
    }

    @Test
    fun `should round trip JSON numbers through a JSON element`() {
        literals.forEach { literal ->
            // when
            val element = Json.encodeToJsonElement(JsonNumber(literal))
            val decoded = Json.decodeFromJsonElement<JsonNumber>(element)

            // then
            assert(element == Json.parseToJsonElement(literal))
            assert(Json.encodeToString(element) == literal)
            assert(decoded == JsonNumber(literal))
        }
    }

    @Test
    fun `should reject decoding a JSON value which is not a number`() {
        listOf("\"1\"", "true", "false", "null", "[1]", "{}").forEach { json ->
            assertFailsWith<SerializationException> {
                Json.decodeFromString<JsonNumber>(json)
            } should {
                have(message == "Expected a JSON number, but was: $json")
            }
        }
    }

    @Test
    fun `should reject decoding a literal which is not a JSON number`() {
        // kotlinx.serialization reads any unquoted literal, so the literal is checked by JsonNumber itself
        listOf("01", "1.", "+1", "NaN").forEach { json ->
            assertFailsWith<IllegalArgumentException> {
                Json.decodeFromString<JsonNumber>(json)
            } should {
                have(message == "Not a JSON number: '$json'")
            }
        }
    }

}
