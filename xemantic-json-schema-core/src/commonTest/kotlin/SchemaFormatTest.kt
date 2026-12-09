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

class SchemaFormatTest {

    private val names = mapOf(
        SchemaFormat.DateTime to "date-time",
        SchemaFormat.Time to "time",
        SchemaFormat.Date to "date",
        SchemaFormat.Duration to "duration",
        SchemaFormat.Email to "email",
        SchemaFormat.IdnEmail to "idn-email",
        SchemaFormat.Hostname to "hostname",
        SchemaFormat.IdnHostname to "idn-hostname",
        SchemaFormat.Ipv4 to "ipv4",
        SchemaFormat.Ipv6 to "ipv6",
        SchemaFormat.Uuid to "uuid",
        SchemaFormat.Uri to "uri",
        SchemaFormat.UriReference to "uri-reference",
        SchemaFormat.Iri to "iri",
        SchemaFormat.IriReference to "iri-reference",
        SchemaFormat.UriTemplate to "uri-template",
        SchemaFormat.JsonPointer to "json-pointer",
        SchemaFormat.RelativeJsonPointer to "relative-json-pointer",
        SchemaFormat.Regex to "regex",
        SchemaFormat.Color to "color",
        SchemaFormat.Phone to "phone",
        SchemaFormat.CreditCard to "credit-card",
        SchemaFormat.Isbn to "isbn",
        SchemaFormat.Currency to "currency",
        SchemaFormat.Binary to "binary",
        SchemaFormat.Md5 to "md5",
        SchemaFormat.Sha1 to "sha1",
        SchemaFormat.Sha256 to "sha256",
        SchemaFormat.CountryCode to "country-code",
        SchemaFormat.LanguageCode to "language-code",
        SchemaFormat.Int32 to "int32",
        SchemaFormat.Int64 to "int64",
        SchemaFormat.Float to "float",
        SchemaFormat.Double to "double"
    )

    @Test
    fun `should name every known string format`() {
        // when
        val named = names.keys.associateWith { it.name }

        // then
        assert(named == names)
    }

    @Test
    fun `should resolve every known name to its string format`() {
        // when
        val resolved = names.values.associateWith { SchemaFormat.of(it) }

        // then
        assert(resolved == names.entries.associate { [format, name] -> name to format })
    }

    @Test
    fun `should resolve an unknown name to an unknown string format`() {
        // when
        val format = SchemaFormat.of("semver")

        // then
        format should {
            be<SchemaFormat.Unknown>()
            have(name == "semver")
        }
    }

    @Test
    fun `should tell unknown string formats apart by their names`() {
        // when
        val same = SchemaFormat.of("semver") == SchemaFormat.of("semver")
        val different = SchemaFormat.of("semver") == SchemaFormat.of("hex")

        // then
        assert(same && !different)
        assert(SchemaFormat.of("semver").hashCode() == SchemaFormat.of("semver").hashCode())
    }

    @Test
    fun `should round trip every known string format`() {
        // when
        val encoded = names.keys.associateWith { Json.encodeToString<SchemaFormat>(it) }
        val decoded = encoded.values.map { Json.decodeFromString<SchemaFormat>(it) }

        // then
        assert(encoded == names.mapValues { [_, name] -> "\"$name\"" })
        assert(decoded == names.keys.toList())
    }

    @Test
    fun `should round trip an unknown string format`() {
        // when
        val decoded = Json.decodeFromString<SchemaFormat>("\"semver\"")
        val encoded = Json.encodeToString(decoded)

        // then
        assert(decoded == SchemaFormat.of("semver"))
        assert(encoded == "\"semver\"")
    }

    @Test
    fun `should reject a string format which is not a string`() {
        assertFailsWith<SerializationException> {
            Json.decodeFromString<SchemaFormat>("true")
        } should {
            have(message == "Expected a JSON string, but was: true")
        }
    }

    @Test
    fun `should render string format as its JSON Schema name in toString`() {
        // when
        val rendered = (names.keys + SchemaFormat.of("semver")).map { it.toString() }

        // then
        assert(rendered == names.values.toList() + "semver")
    }

}
