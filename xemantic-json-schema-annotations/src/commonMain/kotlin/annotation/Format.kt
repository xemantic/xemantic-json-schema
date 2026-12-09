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

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.MetaSerializable

/**
 * The format the string, or the number, must follow.
 * Will add [format](https://json-schema.org/understanding-json-schema/reference/string#format)
 * keyword to generated JSON schema of the `string`, the `integer` or the `number` property.
 *
 * The `format` keyword is open by design, so the format is given by its name:
 * one of the constants of this annotation, like [Format.EMAIL] or [Format.INT64], or any other name.
 *
 * Example usage:
 * ```
 * @Format(Format.EMAIL)
 * val email: String
 *
 * @Format("semver")
 * val version: String
 *
 * @Format(Format.INT64)
 * val id: Long
 * ```
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class Format(
    val value: String
) {

    /**
     * The names of the formats known to `com.xemantic.json.schema.SchemaFormat` of the core module.
     */
    public companion object {

        // Dates and times
        /**
         * A `date-time` format.
         *
         * E.g., `2018-11-13T20:20:39+00:00`.
         */
        public const val DATE_TIME: String = "date-time"

        /**
         * A `time` format.
         *
         * E.g., `20:20:39+00:00`.
         */
        public const val TIME: String = "time"

        /**
         * A `date` format.
         *
         * E.g., `2018-11-13`.
         */
        public const val DATE: String = "date"

        /**
         * A `duration` format.
         *
         * E.g., `P3D`.
         * See [ISO 8601 ABNF for `duration`](https://datatracker.ietf.org/doc/html/rfc3339#appendix-A).
         */
        public const val DURATION: String = "duration"

        // Email addresses
        /**
         * An `email` format.
         *
         * See [RFC 5321, section 4.1.2](https://datatracker.ietf.org/doc/html/rfc5321#section-4.1.2).
         */
        public const val EMAIL: String = "email"

        /**
         * An `idn-email` format.
         *
         * See [RFC 6531](https://datatracker.ietf.org/doc/html/rfc6531).
         */
        public const val IDN_EMAIL: String = "idn-email"

        // Hostnames
        /**
         * A `hostname` format.
         *
         * See [RFC 1123, section 2.1](https://datatracker.ietf.org/doc/html/rfc1123#section-2.1)
         */
        public const val HOSTNAME: String = "hostname"

        /**
         * An `idn-hostname` format.
         *
         * See [RFC5890, section 2.3.2.3](https://datatracker.ietf.org/doc/html/rfc5890#section-2.3.2.3)
         */
        public const val IDN_HOSTNAME: String = "idn-hostname"

        // IP Addresses
        /**
         * An `ipv4` format.
         *
         * IPv4 address, according to dotted-quad ABNF syntax as defined in
         * [RFC 2673, section 3.2](https://datatracker.ietf.org/doc/html/rfc2673#section-3.2)
         */
        public const val IPV4: String = "ipv4"

        /**
         * An `ipv6` format.
         *
         * IPv6 address, as defined in
         * [RFC 2373, section 2.2](http://tools.ietf.org/html/rfc2373#section-2.2)
         */
        public const val IPV6: String = "ipv6"

        // Resource identifiers
        /**
         * A `uuid` format.
         *
         * A Universally Unique Identifier as defined by [RFC 4122](https://datatracker.ietf.org/doc/html/rfc4122).
         * Example: `3e4666bf-d5e5-4aa7-b8ce-cefe41c7568a`
         */
        public const val UUID: String = "uuid"

        /**
         * A `uri` format.
         *
         * A universal resource identifier (URI), according to [RFC3986](http://tools.ietf.org/html/rfc3986).
         */
        public const val URI: String = "uri"

        /**
         * A `uri-reference` format.
         *
         * A URI Reference (either a URI or a relative-reference), according to
         * [RFC3986, section 4.1](http://tools.ietf.org/html/rfc3986#section-4.1).
         */
        public const val URI_REFERENCE: String = "uri-reference"

        /**
         * An `iri` format.
         *
         * The internationalized equivalent of a "uri", according to [RFC3987](https://tools.ietf.org/html/rfc3987).
         */
        public const val IRI: String = "iri"

        /**
         * An `iri-reference` format.
         *
         * The internationalized equivalent of a "uri-reference", according to [RFC3987](https://tools.ietf.org/html/rfc3987).
         */
        public const val IRI_REFERENCE: String = "iri-reference"

        /**
         * A `uri-template` format.
         *
         * A URI Template (of any level) according to [RFC6570](https://tools.ietf.org/html/rfc6570).
         */
        public const val URI_TEMPLATE: String = "uri-template"

        /**
         * A `json-pointer` format.
         *
         * A JSON Pointer, according to [RFC6901](https://tools.ietf.org/html/rfc6901).
         * Should be used only when the entire string contains only JSON Pointer content, e.g. `/foo/bar`.
         * JSON Pointer URI fragments, e.g. `#/foo/bar/` should use `URI_REFERENCE`.
         */
        public const val JSON_POINTER: String = "json-pointer"

        /**
         * A `relative-json-pointer` format.
         *
         * A [relative JSON pointer](https://tools.ietf.org/html/draft-handrews-relative-json-pointer-01).
         */
        public const val RELATIVE_JSON_POINTER: String = "relative-json-pointer"

        /**
         * A `regex` format.
         *
         * A regular expression, which should be valid according to the
         * [ECMA 262](https://www.ecma-international.org/publications-and-standards/standards/ecma-262/) dialect.
         */
        public const val REGEX: String = "regex"

        // Unofficial formats
        /**
         * An unofficial `color` format.
         *
         * Represents a color in hexadecimal format (e.g., "#RRGGBB").
         */
        public const val COLOR: String = "color"

        /**
         * An unofficial `phone` format.
         *
         * Represents a phone number. The exact format may vary depending on the implementation.
         */
        public const val PHONE: String = "phone"

        /**
         * An unofficial `credit-card` format.
         *
         * Represents a credit card number.
         */
        public const val CREDIT_CARD: String = "credit-card"

        /**
         * An unofficial `isbn` format.
         *
         * Represents an International Standard Book Number.
         */
        public const val ISBN: String = "isbn"

        /**
         * An unofficial `currency` format.
         *
         * Represents a currency code (e.g., "USD", "EUR").
         */
        public const val CURRENCY: String = "currency"

        /**
         * An unofficial `binary` format.
         *
         * Represents binary data, typically base64-encoded.
         */
        public const val BINARY: String = "binary"

        /**
         * An unofficial `md5` format.
         *
         * Represents an MD5 hash.
         */
        public const val MD5: String = "md5"

        /**
         * An unofficial `sha1` format.
         *
         * Represents a SHA-1 hash.
         */
        public const val SHA1: String = "sha1"

        /**
         * An unofficial `sha256` format.
         *
         * Represents a SHA-256 hash.
         */
        public const val SHA256: String = "sha256"

        /**
         * An unofficial `country-code` format.
         *
         * Represents a country code (e.g., "US", "GB").
         */
        public const val COUNTRY_CODE: String = "country-code"

        /**
         * An unofficial `language-code` format.
         *
         * Represents a language code (e.g., "en", "fr").
         */
        public const val LANGUAGE_CODE: String = "language-code"

        // Formats of numbers
        /**
         * An `int32` format of an integer, from the format registry of OpenAPI: a signed 32-bit integer.
         */
        public const val INT32: String = "int32"

        /**
         * An `int64` format of an integer, from the format registry of OpenAPI: a signed 64-bit integer.
         */
        public const val INT64: String = "int64"

        /**
         * A `float` format of a number, from the format registry of OpenAPI: a single precision floating point number.
         */
        public const val FLOAT: String = "float"

        /**
         * A `double` format of a number, from the format registry of OpenAPI: a double precision floating point number.
         */
        public const val DOUBLE: String = "double"

    }

}
