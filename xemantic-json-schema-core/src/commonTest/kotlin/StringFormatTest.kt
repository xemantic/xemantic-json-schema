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

class StringFormatTest {

    private val names = mapOf(
        StringFormat.DateTime to "date-time",
        StringFormat.Time to "time",
        StringFormat.Date to "date",
        StringFormat.Duration to "duration",
        StringFormat.Email to "email",
        StringFormat.IdnEmail to "idn-email",
        StringFormat.Hostname to "hostname",
        StringFormat.IdnHostname to "idn-hostname",
        StringFormat.Ipv4 to "ipv4",
        StringFormat.Ipv6 to "ipv6",
        StringFormat.Uuid to "uuid",
        StringFormat.Uri to "uri",
        StringFormat.UriReference to "uri-reference",
        StringFormat.Iri to "iri",
        StringFormat.IriReference to "iri-reference",
        StringFormat.UriTemplate to "uri-template",
        StringFormat.JsonPointer to "json-pointer",
        StringFormat.RelativeJsonPointer to "relative-json-pointer",
        StringFormat.Regex to "regex",
        StringFormat.Color to "color",
        StringFormat.Phone to "phone",
        StringFormat.CreditCard to "credit-card",
        StringFormat.Isbn to "isbn",
        StringFormat.Currency to "currency",
        StringFormat.Binary to "binary",
        StringFormat.Md5 to "md5",
        StringFormat.Sha1 to "sha1",
        StringFormat.Sha256 to "sha256",
        StringFormat.CountryCode to "country-code",
        StringFormat.LanguageCode to "language-code"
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
        val resolved = names.values.associateWith { StringFormat.of(it) }

        // then
        assert(resolved == names.entries.associate { [format, name] -> name to format })
    }

    @Test
    fun `should resolve an unknown name to an unknown string format`() {
        // when
        val format = StringFormat.of("int32")

        // then
        format should {
            be<StringFormat.Unknown>()
            have(name == "int32")
        }
    }

    @Test
    fun `should tell unknown string formats apart by their names`() {
        // when
        val same = StringFormat.of("int32") == StringFormat.of("int32")
        val different = StringFormat.of("int32") == StringFormat.of("int64")

        // then
        assert(same && !different)
        assert(StringFormat.of("int32").hashCode() == StringFormat.of("int32").hashCode())
    }

    @Test
    fun `should round trip every known string format`() {
        // when
        val encoded = names.keys.associateWith { Json.encodeToString<StringFormat>(it) }
        val decoded = encoded.values.map { Json.decodeFromString<StringFormat>(it) }

        // then
        assert(encoded == names.mapValues { [_, name] -> "\"$name\"" })
        assert(decoded == names.keys.toList())
    }

    @Test
    fun `should round trip an unknown string format`() {
        // when
        val decoded = Json.decodeFromString<StringFormat>("\"int32\"")
        val encoded = Json.encodeToString(decoded)

        // then
        assert(decoded == StringFormat.of("int32"))
        assert(encoded == "\"int32\"")
    }

    @Test
    fun `should reject a string format which is not a string`() {
        assertFailsWith<SerializationException> {
            Json.decodeFromString<StringFormat>("true")
        } should {
            have(message == "Expected a JSON string, but was: true")
        }
    }

    @Test
    fun `should render string format as its JSON Schema name in toString`() {
        // when
        val rendered = (names.keys + StringFormat.of("int32")).map { it.toString() }

        // then
        assert(rendered == names.values.toList() + "int32")
    }

}
