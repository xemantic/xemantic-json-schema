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

package com.xemantic.json.schema.annotation

import com.xemantic.json.schema.SchemaFormat
import com.xemantic.kotlin.test.assert
import kotlin.test.Test

class FormatTest {

    @Test
    fun `should name each format known to the model`() {
        // given
        val names = listOf(
            Format.DATE_TIME,
            Format.TIME,
            Format.DATE,
            Format.DURATION,
            Format.EMAIL,
            Format.IDN_EMAIL,
            Format.HOSTNAME,
            Format.IDN_HOSTNAME,
            Format.IPV4,
            Format.IPV6,
            Format.UUID,
            Format.URI,
            Format.URI_REFERENCE,
            Format.IRI,
            Format.IRI_REFERENCE,
            Format.URI_TEMPLATE,
            Format.JSON_POINTER,
            Format.RELATIVE_JSON_POINTER,
            Format.REGEX,
            Format.COLOR,
            Format.PHONE,
            Format.CREDIT_CARD,
            Format.ISBN,
            Format.CURRENCY,
            Format.BINARY,
            Format.MD5,
            Format.SHA1,
            Format.SHA256,
            Format.COUNTRY_CODE,
            Format.LANGUAGE_CODE,
            Format.INT32,
            Format.INT64,
            Format.FLOAT,
            Format.DOUBLE,
        )

        // when
        val resolved = names.map { constantOf(SchemaFormat.of(it)) }

        // then
        assert(resolved == names)
        assert(names.toSet().size == 34)
    }

    /**
     * The constant naming the format.
     *
     * The `when` has no `else` on purpose: a format added to [SchemaFormat] does not compile here until it gets its constant.
     */
    private fun constantOf(format: SchemaFormat): String? = when (format) {
        SchemaFormat.DateTime -> Format.DATE_TIME
        SchemaFormat.Time -> Format.TIME
        SchemaFormat.Date -> Format.DATE
        SchemaFormat.Duration -> Format.DURATION
        SchemaFormat.Email -> Format.EMAIL
        SchemaFormat.IdnEmail -> Format.IDN_EMAIL
        SchemaFormat.Hostname -> Format.HOSTNAME
        SchemaFormat.IdnHostname -> Format.IDN_HOSTNAME
        SchemaFormat.Ipv4 -> Format.IPV4
        SchemaFormat.Ipv6 -> Format.IPV6
        SchemaFormat.Uuid -> Format.UUID
        SchemaFormat.Uri -> Format.URI
        SchemaFormat.UriReference -> Format.URI_REFERENCE
        SchemaFormat.Iri -> Format.IRI
        SchemaFormat.IriReference -> Format.IRI_REFERENCE
        SchemaFormat.UriTemplate -> Format.URI_TEMPLATE
        SchemaFormat.JsonPointer -> Format.JSON_POINTER
        SchemaFormat.RelativeJsonPointer -> Format.RELATIVE_JSON_POINTER
        SchemaFormat.Regex -> Format.REGEX
        SchemaFormat.Color -> Format.COLOR
        SchemaFormat.Phone -> Format.PHONE
        SchemaFormat.CreditCard -> Format.CREDIT_CARD
        SchemaFormat.Isbn -> Format.ISBN
        SchemaFormat.Currency -> Format.CURRENCY
        SchemaFormat.Binary -> Format.BINARY
        SchemaFormat.Md5 -> Format.MD5
        SchemaFormat.Sha1 -> Format.SHA1
        SchemaFormat.Sha256 -> Format.SHA256
        SchemaFormat.CountryCode -> Format.COUNTRY_CODE
        SchemaFormat.LanguageCode -> Format.LANGUAGE_CODE
        SchemaFormat.Int32 -> Format.INT32
        SchemaFormat.Int64 -> Format.INT64
        SchemaFormat.Float -> Format.FLOAT
        SchemaFormat.Double -> Format.DOUBLE
        is SchemaFormat.Unknown -> null
    }

}
