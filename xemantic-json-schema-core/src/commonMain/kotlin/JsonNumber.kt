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

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

/**
 * A JSON number, keeping its exact [literal].
 *
 * The numeric keywords of a schema are not bound to a Kotlin number type:
 * real-world specifications use values exceeding the range of [Long] (e.g. `-9223372036854776000`),
 * and a literal like `1` or `1.0` has to stay as written to survive a round trip.
 * Convert it with [toDouble], [toLongOrNull], or [toIntOrNull], when needed.
 *
 * @property literal the number as written in JSON, e.g. `0`, `-1.5` or `1e-9`.
 * @throws IllegalArgumentException if the [literal] is not a JSON number.
 */
@Serializable(with = JsonNumberSerializer::class)
@JvmInline
public value class JsonNumber(
    public val literal: String
) {

    init {
        require(JSON_NUMBER.matches(literal)) {
            "Not a JSON number: '$literal'"
        }
    }

    /**
     * The value of this number as the nearest [Double].
     *
     * It might lose precision, e.g. for `0.1` or an integer beyond 2^53,
     * and it is infinite when the number exceeds the range of [Double] (`1e400`),
     * or zero, when the number is too small to be represented (`1e-400`).
     */
    public fun toDouble(): Double = literal.toDouble()

    /**
     * The value of this number as a [Long],
     * or `null` if it is not written as an integer, or does not fit in a [Long].
     */
    public fun toLongOrNull(): Long? = literal.toLongOrNull()

    /**
     * The value of this number as an [Int],
     * or `null` if it is not written as an integer, or does not fit in an [Int].
     */
    public fun toIntOrNull(): Int? = literal.toIntOrNull()

    override fun toString(): String = literal

}

/**
 * Creates a [JsonNumber] of the given integer [value].
 */
public fun JsonNumber(value: Int): JsonNumber = JsonNumber(value.toString())

/**
 * Creates a [JsonNumber] of the given integer [value].
 */
public fun JsonNumber(value: Long): JsonNumber = JsonNumber(value.toString())

/**
 * Creates a [JsonNumber] of the given [value].
 *
 * The literal is the same on every platform, the one the JVM writes a `Double` with:
 * the shortest digits identifying the value, always with a fraction (`1.0`, `0.001`, `1234567.0`),
 * and in the scientific notation below `0.001`, and from `10000000` on (`1.0E-5`, `1.0E7`).
 * As the equality of a [JsonNumber] is the one of its literal, `JsonNumber(1.0)` equals `JsonNumber("1.0")`, but not `JsonNumber(1)`.
 *
 * @throws IllegalArgumentException if the [value] is not finite.
 */
public fun JsonNumber(value: Double): JsonNumber {
    require(value.isFinite()) {
        "A JSON number has to be finite, but was: $value"
    }
    return JsonNumber(canonicalLiteral(value.toString()))
}

/**
 * The literal of a `Double` written by any platform (`1`, `1e+21` and `0.00001` on JS) in the form the JVM writes it in.
 */
private fun canonicalLiteral(text: String): String {
    val sign = if (text.startsWith('-')) "-" else ""
    val parts = text.removePrefix("-").split('e', 'E')
    val integer = parts[0].substringBefore('.')
    val fraction = parts[0].substringAfter('.', missingDelimiterValue = "")
    // the value is 0.DIGITS * 10^point
    var point = integer.length + (parts.getOrNull(1)?.toInt() ?: 0)
    var digits = integer + fraction
    val leadingZeros = digits.length - digits.trimStart('0').length
    digits = digits.trimStart('0').trimEnd('0')
    if (digits.isEmpty()) return "${sign}0.0"
    point -= leadingZeros
    val exponent = point - 1
    val unsigned = when {
        exponent < -3 || exponent >= 7 -> "${digits[0]}.${digits.drop(1).ifEmpty { "0" }}E$exponent"
        point <= 0 -> "0.${"0".repeat(-point)}$digits"
        point >= digits.length -> "$digits${"0".repeat(point - digits.length)}.0"
        else -> "${digits.take(point)}.${digits.drop(point)}"
    }
    return sign + unsigned
}

// anchored, and without a repeated group, see CLAUDE.md
private val JSON_NUMBER = Regex("^-?(?:0|[1-9][0-9]*)(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?$")
