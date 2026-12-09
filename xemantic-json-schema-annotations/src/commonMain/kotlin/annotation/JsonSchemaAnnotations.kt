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

// The annotations target properties and classes only, never types:
// kotlinx.serialization does not keep the annotation of a type (`List<@Pattern("…") String>`, `val name: @Title("…") String`)
// in the serial descriptor, so it would compile and be silently ignored.

/**
 * Adds [title](https://json-schema.org/understanding-json-schema/reference/annotations) keyword
 * to generated JSON Schema of the property.
 *
 * A title will preferably be short, whereas a [Description] will provide a more lengthy explanation
 * about the purpose of the data described by the schema.
 *
 * If the [Title] annotation is not found on the property, the JSON Schema generator will
 * attempt to read it from the class of the property.
 *
 * Note: Quite often the property name is already self-explanatory and does not require a title.
 * In practical use cases, the [Description] might be used much more often than [Title].
 *
 * Example usage:
 * ```
 * @Title("User ID")
 * val id: String
 * ```
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class Title(
    val value: String
)

/**
 * Adds [description](https://json-schema.org/understanding-json-schema/reference/annotations) keyword
 * to generated JSON Schema of the property.
 *
 * The [Description] provides explanation about the purpose of the data described by the schema
 * (Compare with [Title]).
 *
 * If the [Description] annotation is not found on the property, the JSON Schema generator will
 * attempt to read it from the class of the property.
 *
 * Example usage:
 * ```
 * @Description("A unique identifier for the user")
 * val id: String
 * ```
 *
 * Note: this annotation, like every other one of this package, is a [MetaSerializable] one,
 * so a class annotated with it becomes serializable, even without the `@Serializable` annotation.
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class Description(
    val value: String
)

/**
 * Adds [default](https://json-schema.org/understanding-json-schema/reference/annotations) keyword
 * to generated JSON Schema of the property: the value assumed when the property is absent.
 *
 * The serial descriptor of a class does not know the default values of its properties, so the value has to be repeated here.
 * For a property serialized as a string (a `String`, a `Char`, an enum, …) it is the string itself,
 * and for any other property it is a JSON value.
 *
 * Example usage:
 * ```
 * @Default("pending")
 * val status: String = "pending"
 *
 * @Default("10")
 * val limit: Int = 10
 *
 * @Default("[]")
 * val tags: List<String> = emptyList()
 * ```
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class Default(
    val value: String
)

/**
 * Adds [examples](https://json-schema.org/understanding-json-schema/reference/annotations) keyword
 * to generated JSON Schema of the property.
 *
 * Each value is given like the one of [Default]:
 * the string itself for a property serialized as a string, and a JSON value for any other property.
 *
 * Example usage:
 * ```
 * @Examples("Berlin", "Warsaw")
 * val city: String
 * ```
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class Examples(
    vararg val values: String
)

/**
 * Adds the [deprecated](https://json-schema.org/understanding-json-schema/reference/annotations) keyword
 * to generated JSON Schema of the property.
 *
 * The `kotlin.Deprecated` annotation is not visible to the JSON Schema generator, hence this one.
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class SchemaDeprecated

/**
 * Adds the [readOnly](https://json-schema.org/understanding-json-schema/reference/annotations) keyword
 * to generated JSON Schema of the property: its value is managed by the owner of the data, and should not be sent to it.
 *
 * Example usage:
 * ```
 * @ReadOnly
 * val createdAt: String
 * ```
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class ReadOnly

/**
 * Adds the [writeOnly](https://json-schema.org/understanding-json-schema/reference/annotations) keyword
 * to generated JSON Schema of the property: its value may be sent, but it is never returned.
 *
 * Example usage:
 * ```
 * @WriteOnly
 * val password: String
 * ```
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class WriteOnly

// String annotations
/**
 * Minimal length of the string.
 * Will add [minLength](https://json-schema.org/understanding-json-schema/reference/string#length)
 * keyword to generated JSON schema of the `string` property.
 *
 * Usually used in conjunction with [MaxLength].
 * A negative value fails the generation of the schema.
 *
 * Example usage:
 * ```
 * @MinLength(8)
 * val password: String
 * ```
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class MinLength(
    val value: Long
)

/**
 * Maximal length of the string.
 * Will add [maxLength](https://json-schema.org/understanding-json-schema/reference/string#length)
 * keyword to generated JSON schema of the `string` property.
 *
 * Usually used in conjunction with [MinLength].
 * A negative value fails the generation of the schema.
 *
 * Example usage:
 * ```
 * @MaxLength(50)
 * val username: String
 * ```
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class MaxLength(
    val value: Long
)

/**
 * The regex pattern the string must follow.
 * Will add [pattern](https://json-schema.org/understanding-json-schema/reference/string#regexp)
 * keyword to generated JSON schema of the `string` property.
 *
 * Example usage:
 * ```
 * @Pattern("[A-Z]{2}\\d{9}")
 * val passportNumber: String
 * ```
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class Pattern(
    val value: String
) {

    public companion object {

        /**
         * The regular expression pattern of a decimal number.
         *
         * @see DECIMAL
         */
        public const val DECIMAL_REGEX: String = "^-?\\d+(\\.\\d+)?$"

        /**
         * The default instance of the Pattern annotation for decimal number.
         *
         * @see DECIMAL_REGEX
         */
        public val DECIMAL: Pattern = Pattern(DECIMAL_REGEX)

    }

}

/**
 * The encoding of the string.
 * Will add [contentEncoding](https://json-schema.org/understanding-json-schema/reference/non_json_data)
 * keyword to generated JSON schema of the `string` property.
 *
 * The encoding is given by its name: one of the constants of this annotation, like [Encoding.BASE64], or any other name.
 * It should be used together with [ContentMediaType].
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class Encoding(
    val value: String
) {

    /**
     * The names of the encodings JSON Schema refers to:
     * the ones of [RFC 2045, section 6.1](https://datatracker.ietf.org/doc/html/rfc2045#section-6.1),
     * and of [RFC 4648](https://datatracker.ietf.org/doc/html/rfc4648).
     */
    public companion object {

        /**
         * The `7bit` encoding: lines of US-ASCII characters.
         */
        public const val SEVEN_BIT: String = "7bit"

        /**
         * The `8bit` encoding: lines which may contain non-ASCII characters.
         */
        public const val EIGHT_BIT: String = "8bit"

        /**
         * The `binary` encoding: any sequence of octets.
         */
        public const val BINARY: String = "binary"

        /**
         * The `quoted-printable` encoding.
         */
        public const val QUOTED_PRINTABLE: String = "quoted-printable"

        /**
         * The `base16` encoding: hexadecimal digits.
         */
        public const val BASE16: String = "base16"

        /**
         * The `base32` encoding.
         */
        public const val BASE32: String = "base32"

        /**
         * The `base64` encoding.
         */
        public const val BASE64: String = "base64"

        /**
         * The `base64url` encoding: base64 with the URL and filename safe alphabet.
         */
        public const val BASE64URL: String = "base64url"

    }

}

/**
 * The content media type of the string.
 * Will add [contentMediaType](https://json-schema.org/understanding-json-schema/reference/non_json_data)
 * keyword to generated JSON schema of the `string` property.
 *
 * It should be used together with [Encoding].
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class ContentMediaType(
    val value: String
)

// number annotations
/**
 * The minimal value of the number.
 * Will add [minimum](https://json-schema.org/understanding-json-schema/reference/numeric#range)
 * keyword to generated JSON schema of the `integer` or `number` property. If [exclusive] flag is `true`,
 * then `exclusiveMinimum` keywords will be used instead.
 *
 * The value is a JSON number literal, which is written to the schema as it is,
 * so it is not limited to the range and the precision of a Kotlin number type.
 *
 * Usually it will be used together with [Max].
 *
 * @param value The minimum value allowed, as a JSON number literal.
 * @param exclusive Whether the minimum is exclusive (default is false).
 *
 * Example usage:
 * ```
 * @Min("0")
 * val nonNegative: Int
 *
 * @Min("0.5", exclusive = true)
 * val greaterThanHalf: Double
 * ```
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class Min(
    val value: String,
    val exclusive: Boolean = false
)

/**
 * The maximal value of the number.
 * Will add [maximum](https://json-schema.org/understanding-json-schema/reference/numeric#range)
 * keyword to generated JSON schema of the `integer` or `number` property. If [exclusive] flag is `true`,
 * then `exclusiveMaximum` keywords will be used instead.
 *
 * The value is a JSON number literal, see [Min].
 * Usually it will be used together with [Min].
 *
 * @param value The maximum value allowed, as a JSON number literal.
 * @param exclusive Whether the maximum is exclusive (default is false).
 *
 * Example usage:
 * ```
 * @Max("100")
 * val percentage: Int
 *
 * @Max("1", exclusive = true)
 * val lessThanOne: Double
 * ```
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class Max(
    val value: String,
    val exclusive: Boolean = false
)

/**
 * The `multiple of` property of the number.
 * Will add [multipleOf](https://json-schema.org/understanding-json-schema/reference/numeric#multiples)
 * keyword to generated JSON schema of the `integer` or `number` property.
 *
 * @param value The number the value has to be a multiple of, as a JSON number literal, see [Min].
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class MultipleOf(
    val value: String
)

// Array annotations
/**
 * Adds [title](https://json-schema.org/understanding-json-schema/reference/annotations) keyword
 * to generated JSON Schema of the array `items` property.
 *
 * A title will preferably be short, whereas a [Description] will provide a more lengthy explanation
 * about the purpose of the data described by the schema.
 *
 * If the [Title] annotation is not found on the property, the JSON Schema generator will
 * attempt to read it from the class of the property.
 *
 * Note: Quite often the property name is already self-explanatory and does not require a title.
 * In practical use cases, the [Description] might be used much more often than [Title].
 *
 * Example usage:
 * ```
 * @ItemTitle("A user")
 * val users: List<User>
 * ```
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class ItemTitle(
    val value: String
)

/**
 * Adds [description](https://json-schema.org/understanding-json-schema/reference/annotations) keyword
 * to generated JSON Schema of the array `items` property.
 *
 * The [Description] provides explanation about the purpose of the data described by the schema
 * (Compare with [Title]).
 *
 * If the [Description] annotation is not found on the property, the JSON Schema generator will
 * attempt to read it from the class of the property.
 *
 * Example usage:
 * ```
 * @ItemDescription("Describes a person or non-human agent who can access this system")
 * val users: List<User>
 * ```
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class ItemDescription(
    val value: String
)

/**
 * The minimum number of items property of the array.
 * Will add [minItems](https://json-schema.org/understanding-json-schema/reference/array#length)
 * keyword to generated JSON schema of the `array` property.
 *
 * Usually used in conjunction with [MaxItems].
 * A negative value fails the generation of the schema.
 *
 * Example usage:
 * ```
 * @MinItems(1)
 * val nonEmptyList: List<String>
 * ```
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class MinItems(
    val value: Long
)

/**
 * The maximum number of items property of the array.
 * Will add [maxItems](https://json-schema.org/understanding-json-schema/reference/array#length)
 * keyword to generated JSON schema of the `array` property.
 *
 * Usually used in conjunction with [MinItems].
 * A negative value fails the generation of the schema.
 *
 * Example usage:
 * ```
 * @MaxItems(10)
 * val limitedList: List<String>
 * ```
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class MaxItems(
    val value: Long
)

/**
 * The uniqueness of array items.
 * Will add [uniqueItems](https://json-schema.org/understanding-json-schema/reference/array#uniqueItems)
 * keyword to generated JSON schema of the `array` property.
 *
 * If annotated, all items in the list must be unique.
 * Uniqueness is determined by comparing the JSON representation of each item.
 *
 * Example usage:
 * ```
 * @UniqueItems
 * val tags: List<String>
 * ```
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class UniqueItems

// Map annotations
/**
 * The minimum number of entries of the map.
 * Will add [minProperties](https://json-schema.org/understanding-json-schema/reference/object#size)
 * keyword to generated JSON schema of the map property.
 *
 * Usually used in conjunction with [MaxProperties].
 * A negative value fails the generation of the schema.
 *
 * Example usage:
 * ```
 * @MinProperties(1)
 * val labels: Map<String, String>
 * ```
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class MinProperties(
    val value: Long
)

/**
 * The maximum number of entries of the map.
 * Will add [maxProperties](https://json-schema.org/understanding-json-schema/reference/object#size)
 * keyword to generated JSON schema of the map property.
 *
 * Usually used in conjunction with [MinProperties].
 * A negative value fails the generation of the schema.
 *
 * Example usage:
 * ```
 * @MaxProperties(10)
 * val labels: Map<String, String>
 * ```
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class MaxProperties(
    val value: Long
)

/**
 * The regex pattern the keys of the map must follow.
 * Will add [propertyNames](https://json-schema.org/understanding-json-schema/reference/object#propertyNames)
 * keyword, with the `pattern`, to generated JSON schema of the map property.
 *
 * A [Pattern] of a map describes its values instead.
 *
 * Example usage:
 * ```
 * @KeyPattern("^[a-z_]+$")
 * val labels: Map<String, String>
 * ```
 */
@OptIn(ExperimentalSerializationApi::class)
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.CLASS)
@MetaSerializable
public annotation class KeyPattern(
    val value: String
)
