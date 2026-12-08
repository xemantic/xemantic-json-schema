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
import com.xemantic.kotlin.test.be
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.should
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertFailsWith

class JsonTypeTest {

    private val names = mapOf(
        JsonType.Object to "object",
        JsonType.Array to "array",
        JsonType.String to "string",
        JsonType.Number to "number",
        JsonType.Integer to "integer",
        JsonType.Boolean to "boolean",
        JsonType.Null to "null"
    )

    @Test
    fun `should name every known JSON type`() {
        // when
        val named = names.keys.associateWith { it.name }

        // then
        assert(named == names)
    }

    @Test
    fun `should resolve every known name to its JSON type`() {
        // when
        val resolved = names.values.associateWith { JsonType.of(it) }

        // then
        assert(resolved == names.entries.associate { [type, name] -> name to type })
    }

    @Test
    fun `should resolve an unknown name to an unknown JSON type`() {
        // when
        val type = JsonType.of("float")

        // then
        type should {
            be<JsonType.Unknown>()
            have(name == "float")
        }
    }

    @Test
    fun `should resolve a name which is not lowercase to an unknown JSON type`() {
        // when
        val type = JsonType.of("STRING")

        // then
        assert(type is JsonType.Unknown && type != JsonType.String)
    }

    @Test
    fun `should tell unknown JSON types apart by their names`() {
        // when
        val same = JsonType.of("float") == JsonType.of("float")
        val different = JsonType.of("float") == JsonType.of("decimal")

        // then
        assert(same && !different)
        assert(JsonType.of("float").hashCode() == JsonType.of("float").hashCode())
    }

    @Test
    fun `should encode every known JSON type as its JSON Schema name`() {
        // when
        val encoded = names.keys.associateWith { Json.encodeToString<JsonType>(it) }

        // then
        assert(encoded == names.mapValues { [_, name] -> "\"$name\"" })
    }

    @Test
    fun `should decode every known JSON type from its JSON Schema name`() {
        // when
        val decoded = names.values.associateWith { Json.decodeFromString<JsonType>("\"$it\"") }

        // then
        assert(decoded == names.entries.associate { [type, name] -> name to type })
    }

    @Test
    fun `should round trip an unknown JSON type`() {
        // when
        val decoded = Json.decodeFromString<JsonType>("\"float\"")
        val encoded = Json.encodeToString(decoded)

        // then
        assert(decoded == JsonType.of("float"))
        assert(encoded == "\"float\"")
    }

    @Test
    fun `should reject a JSON type which is not a string`() {
        assertFailsWith<SerializationException> {
            Json.decodeFromString<JsonType>("5")
        } should {
            have(message == "Expected a JSON string, but was: 5")
        }
    }

    @Test
    fun `should render JSON type as its JSON Schema name in toString`() {
        // when
        val rendered = (names.keys + JsonType.of("float")).map { it.toString() }

        // then
        assert(rendered == names.values.toList() + "float")
    }

}
