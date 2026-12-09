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

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * A format, as named by the `format` keyword of a [JsonSchema].
 *
 * The formats JSON Schema defines are
 * [the ones of strings](https://json-schema.org/understanding-json-schema/reference/string#format),
 * but the keyword applies to an instance of any type, and it is open by design:
 * the formats of numbers come from the [format registry of OpenAPI](https://spec.openapis.org/registry/format/),
 * and a name this library does not know, e.g. `semver`, is kept as an [Unknown] format,
 * so a decoded schema is encoded back unchanged.
 *
 * @property name the name of this format, as written in a schema, e.g. `date-time`.
 */
@Serializable(with = SchemaFormatSerializer::class)
public sealed class SchemaFormat(public val name: String) {

    // Dates and times
    /**
     * A `date-time` format.
     *
     * E.g., `2018-11-13T20:20:39+00:00`.
     */
    public data object DateTime : SchemaFormat("date-time")

    /**
     * A `time` format.
     *
     * E.g., `20:20:39+00:00`.
     */
    public data object Time : SchemaFormat("time")

    /**
     * A `date` format.
     *
     * E.g., `2018-11-13`.
     */
    public data object Date : SchemaFormat("date")

    /**
     * A `duration` format.
     *
     * E.g., `P3D`.
     * See [ISO 8601 ABNF for `duration`](https://datatracker.ietf.org/doc/html/rfc3339#appendix-A).
     */
    public data object Duration : SchemaFormat("duration")

    // Email addresses
    /**
     * An `email` format.
     *
     * See [RFC 5321, section 4.1.2](https://datatracker.ietf.org/doc/html/rfc5321#section-4.1.2).
     */
    public data object Email : SchemaFormat("email")

    /**
     * An `idn-email` format.
     *
     * See [RFC 6531](https://datatracker.ietf.org/doc/html/rfc6531).
     */
    public data object IdnEmail : SchemaFormat("idn-email")

    // Hostnames
    /**
     * A `hostname` format.
     *
     * See [RFC 1123, section 2.1](https://datatracker.ietf.org/doc/html/rfc1123#section-2.1)
     */
    public data object Hostname : SchemaFormat("hostname")

    /**
     * An `idn-hostname` format.
     *
     * See [RFC5890, section 2.3.2.3](https://datatracker.ietf.org/doc/html/rfc5890#section-2.3.2.3)
     */
    public data object IdnHostname : SchemaFormat("idn-hostname")

    // IP Addresses
    /**
     * An `ipv4` format.
     *
     * IPv4 address, according to dotted-quad ABNF syntax as defined in
     * [RFC 2673, section 3.2](https://datatracker.ietf.org/doc/html/rfc2673#section-3.2)
     */
    public data object Ipv4 : SchemaFormat("ipv4")

    /**
     * An `ipv6` format.
     *
     * IPv6 address, as defined in
     * [RFC 2373, section 2.2](http://tools.ietf.org/html/rfc2373#section-2.2)
     */
    public data object Ipv6 : SchemaFormat("ipv6")

    // Resource identifiers
    /**
     * A `uuid` format.
     *
     * A Universally Unique Identifier as defined by [RFC 4122](https://datatracker.ietf.org/doc/html/rfc4122).
     * Example: `3e4666bf-d5e5-4aa7-b8ce-cefe41c7568a`
     */
    public data object Uuid : SchemaFormat("uuid")

    /**
     * A `uri` format.
     *
     * A universal resource identifier (URI), according to [RFC3986](http://tools.ietf.org/html/rfc3986).
     */
    public data object Uri : SchemaFormat("uri")

    /**
     * A `uri-reference` format.
     *
     * A URI Reference (either a URI or a relative-reference), according to
     * [RFC3986, section 4.1](http://tools.ietf.org/html/rfc3986#section-4.1).
     */
    public data object UriReference : SchemaFormat("uri-reference")

    /**
     * An `iri` format.
     *
     * The internationalized equivalent of a "uri", according to [RFC3987](https://tools.ietf.org/html/rfc3987).
     */
    public data object Iri : SchemaFormat("iri")

    /**
     * An `iri-reference` format.
     *
     * The internationalized equivalent of a "uri-reference", according to [RFC3987](https://tools.ietf.org/html/rfc3987).
     */
    public data object IriReference : SchemaFormat("iri-reference")

    /**
     * A `uri-template` format.
     *
     * A URI Template (of any level) according to [RFC6570](https://tools.ietf.org/html/rfc6570).
     */
    public data object UriTemplate : SchemaFormat("uri-template")

    /**
     * A `json-pointer` format.
     *
     * A JSON Pointer, according to [RFC6901](https://tools.ietf.org/html/rfc6901).
     * Should be used only when the entire string contains only JSON Pointer content, e.g. `/foo/bar`.
     * JSON Pointer URI fragments, e.g. `#/foo/bar/` should use [UriReference].
     */
    public data object JsonPointer : SchemaFormat("json-pointer")

    /**
     * A `relative-json-pointer` format.
     *
     * A [relative JSON pointer](https://tools.ietf.org/html/draft-handrews-relative-json-pointer-01).
     */
    public data object RelativeJsonPointer : SchemaFormat("relative-json-pointer")

    /**
     * A `regex` format.
     *
     * A regular expression, which should be valid according to the
     * [ECMA 262](https://www.ecma-international.org/publications-and-standards/standards/ecma-262/) dialect.
     */
    public data object Regex : SchemaFormat("regex")

    // Unofficial formats
    /**
     * An unofficial `color` format.
     *
     * Represents a color in hexadecimal format (e.g., "#RRGGBB").
     */
    public data object Color : SchemaFormat("color")

    /**
     * An unofficial `phone` format.
     *
     * Represents a phone number. The exact format may vary depending on the implementation.
     */
    public data object Phone : SchemaFormat("phone")

    /**
     * An unofficial `credit-card` format.
     *
     * Represents a credit card number.
     */
    public data object CreditCard : SchemaFormat("credit-card")

    /**
     * An unofficial `isbn` format.
     *
     * Represents an International Standard Book Number.
     */
    public data object Isbn : SchemaFormat("isbn")

    /**
     * An unofficial `currency` format.
     *
     * Represents a currency code (e.g., "USD", "EUR").
     */
    public data object Currency : SchemaFormat("currency")

    /**
     * An unofficial `binary` format.
     *
     * Represents binary data, typically base64-encoded.
     */
    public data object Binary : SchemaFormat("binary")

    /**
     * An unofficial `md5` format.
     *
     * Represents an MD5 hash.
     */
    public data object Md5 : SchemaFormat("md5")

    /**
     * An unofficial `sha1` format.
     *
     * Represents a SHA-1 hash.
     */
    public data object Sha1 : SchemaFormat("sha1")

    /**
     * An unofficial `sha256` format.
     *
     * Represents a SHA-256 hash.
     */
    public data object Sha256 : SchemaFormat("sha256")

    /**
     * An unofficial `country-code` format.
     *
     * Represents a country code (e.g., "US", "GB").
     */
    public data object CountryCode : SchemaFormat("country-code")

    /**
     * An unofficial `language-code` format.
     *
     * Represents a language code (e.g., "en", "fr").
     */
    public data object LanguageCode : SchemaFormat("language-code")

    // Formats of numbers
    /**
     * An `int32` format of an integer, from the format registry of OpenAPI: a signed 32-bit integer.
     */
    public data object Int32 : SchemaFormat("int32")

    /**
     * An `int64` format of an integer, from the format registry of OpenAPI: a signed 64-bit integer.
     */
    public data object Int64 : SchemaFormat("int64")

    /**
     * A `float` format of a number, from the format registry of OpenAPI: a single precision floating point number.
     */
    public data object Float : SchemaFormat("float")

    /**
     * A `double` format of a number, from the format registry of OpenAPI: a double precision floating point number.
     */
    public data object Double : SchemaFormat("double")

    /**
     * A format of a name this library does not know.
     *
     * It can be obtained only with [SchemaFormat.of], so a known name never becomes an unknown format.
     */
    public class Unknown internal constructor(name: String) : SchemaFormat(name) {

        override fun equals(other: Any?): Boolean = other is Unknown && other.name == name

        override fun hashCode(): Int = name.hashCode()

    }

    final override fun toString(): String = name

    public companion object {

        /**
         * The format of the given [name], or an [Unknown] one if the name is not known.
         */
        // a `when`, not a list of the objects: on the JVM such a list, built while
        // the first object initializes its superclass, would hold `null` in its place
        public fun of(name: String): SchemaFormat = when (name) {
            "date-time" -> DateTime
            "time" -> Time
            "date" -> Date
            "duration" -> Duration
            "email" -> Email
            "idn-email" -> IdnEmail
            "hostname" -> Hostname
            "idn-hostname" -> IdnHostname
            "ipv4" -> Ipv4
            "ipv6" -> Ipv6
            "uuid" -> Uuid
            "uri" -> Uri
            "uri-reference" -> UriReference
            "iri" -> Iri
            "iri-reference" -> IriReference
            "uri-template" -> UriTemplate
            "json-pointer" -> JsonPointer
            "relative-json-pointer" -> RelativeJsonPointer
            "regex" -> Regex
            "color" -> Color
            "phone" -> Phone
            "credit-card" -> CreditCard
            "isbn" -> Isbn
            "currency" -> Currency
            "binary" -> Binary
            "md5" -> Md5
            "sha1" -> Sha1
            "sha256" -> Sha256
            "country-code" -> CountryCode
            "language-code" -> LanguageCode
            "int32" -> Int32
            "int64" -> Int64
            "float" -> Float
            "double" -> Double
            else -> Unknown(name)
        }

    }

}

internal object SchemaFormatSerializer : KSerializer<SchemaFormat> {

    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor(
        serialName = "com.xemantic.json.schema.SchemaFormat",
        kind = PrimitiveKind.STRING
    )

    override fun serialize(encoder: Encoder, value: SchemaFormat) {
        encoder.encodeString(value.name)
    }

    @OptIn(InternalJsonSchemaApi::class)
    override fun deserialize(decoder: Decoder): SchemaFormat = SchemaFormat.of(StrictStringSerializer.deserialize(decoder))

}
