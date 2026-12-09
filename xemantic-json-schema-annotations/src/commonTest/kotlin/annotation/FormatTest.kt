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

import com.xemantic.json.schema.StringFormat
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
        )

        // when
        val resolved = names.map { constantOf(StringFormat.of(it)) }

        // then
        assert(resolved == names)
        assert(names.toSet().size == 30)
    }

    /**
     * The constant naming the format.
     *
     * The `when` has no `else` on purpose: a format added to [StringFormat] does not compile here until it gets its constant.
     */
    private fun constantOf(format: StringFormat): String? = when (format) {
        StringFormat.DateTime -> Format.DATE_TIME
        StringFormat.Time -> Format.TIME
        StringFormat.Date -> Format.DATE
        StringFormat.Duration -> Format.DURATION
        StringFormat.Email -> Format.EMAIL
        StringFormat.IdnEmail -> Format.IDN_EMAIL
        StringFormat.Hostname -> Format.HOSTNAME
        StringFormat.IdnHostname -> Format.IDN_HOSTNAME
        StringFormat.Ipv4 -> Format.IPV4
        StringFormat.Ipv6 -> Format.IPV6
        StringFormat.Uuid -> Format.UUID
        StringFormat.Uri -> Format.URI
        StringFormat.UriReference -> Format.URI_REFERENCE
        StringFormat.Iri -> Format.IRI
        StringFormat.IriReference -> Format.IRI_REFERENCE
        StringFormat.UriTemplate -> Format.URI_TEMPLATE
        StringFormat.JsonPointer -> Format.JSON_POINTER
        StringFormat.RelativeJsonPointer -> Format.RELATIVE_JSON_POINTER
        StringFormat.Regex -> Format.REGEX
        StringFormat.Color -> Format.COLOR
        StringFormat.Phone -> Format.PHONE
        StringFormat.CreditCard -> Format.CREDIT_CARD
        StringFormat.Isbn -> Format.ISBN
        StringFormat.Currency -> Format.CURRENCY
        StringFormat.Binary -> Format.BINARY
        StringFormat.Md5 -> Format.MD5
        StringFormat.Sha1 -> Format.SHA1
        StringFormat.Sha256 -> Format.SHA256
        StringFormat.CountryCode -> Format.COUNTRY_CODE
        StringFormat.LanguageCode -> Format.LANGUAGE_CODE
        is StringFormat.Unknown -> null
    }

}
