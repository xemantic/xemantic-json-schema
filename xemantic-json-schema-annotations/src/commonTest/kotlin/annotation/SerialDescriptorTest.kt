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

import com.xemantic.kotlin.test.assert
import kotlinx.serialization.Serializable
import kotlinx.serialization.serializer
import kotlin.test.Test

/**
 * What this module promises to any tool reading the annotations:
 * each of them is kept in the serial descriptor of the annotated class, or property.
 */
class SerialDescriptorTest {

    @Serializable
    @Title("a title")
    @Description("a description")
    @Default("a default")
    @Examples("one", "two")
    @SchemaDeprecated
    @ReadOnly
    @WriteOnly
    @MinLength(1)
    @MaxLength(2)
    @Pattern("a pattern")
    @Format(Format.EMAIL)
    @Encoding(Encoding.BASE64)
    @ContentMediaType("image/png")
    @Min("3")
    @Max("4", exclusive = true)
    @MultipleOf("5")
    @ItemTitle("an item title")
    @ItemDescription("an item description")
    @MinItems(6)
    @MaxItems(7)
    @UniqueItems
    @MinProperties(8)
    @MaxProperties(9)
    @KeyPattern("a key pattern")
    @Suppress("unused") // only its descriptor is read
    class Annotated(
        @Title("a title")
        @Description("a description")
        @Default("a default")
        @Examples("one", "two")
        @SchemaDeprecated
        @ReadOnly
        @WriteOnly
        @MinLength(1)
        @MaxLength(2)
        @Pattern("a pattern")
        @Format(Format.EMAIL)
        @Encoding(Encoding.BASE64)
        @ContentMediaType("image/png")
        @Min("3")
        @Max("4", exclusive = true)
        @MultipleOf("5")
        @ItemTitle("an item title")
        @ItemDescription("an item description")
        @MinItems(6)
        @MaxItems(7)
        @UniqueItems
        @MinProperties(8)
        @MaxProperties(9)
        @KeyPattern("a key pattern")
        val property: String
    )

    // no @Serializable: the annotations are @MetaSerializable ones
    @Description("described only")
    @Suppress("unused") // only its descriptor is read
    class Described(
        val property: String
    )

    private val all = listOf(
        "Title(a title)",
        "Description(a description)",
        "Default(a default)",
        "Examples(one, two)",
        "SchemaDeprecated",
        "ReadOnly",
        "WriteOnly",
        "MinLength(1)",
        "MaxLength(2)",
        "Pattern(a pattern)",
        "Format(email)",
        "Encoding(base64)",
        "ContentMediaType(image/png)",
        "Min(3, exclusive = false)",
        "Max(4, exclusive = true)",
        "MultipleOf(5)",
        "ItemTitle(an item title)",
        "ItemDescription(an item description)",
        "MinItems(6)",
        "MaxItems(7)",
        "UniqueItems",
        "MinProperties(8)",
        "MaxProperties(9)",
        "KeyPattern(a key pattern)"
    )

    @Test
    fun `should keep each annotation of a class in its serial descriptor`() {
        // when
        val annotations = serializer<Annotated>().descriptor.annotations

        // then
        assert(annotations.map { it.rendered() } == all)
    }

    @Test
    fun `should keep each annotation of a property in the serial descriptor of its class`() {
        // when
        val annotations = serializer<Annotated>().descriptor.getElementAnnotations(0)

        // then
        assert(annotations.map { it.rendered() } == all)
    }

    @Test
    fun `should make a class serializable without the Serializable annotation`() {
        // when
        val descriptor = serializer<Described>().descriptor

        // then
        assert(descriptor.annotations.map { it.rendered() } == listOf("Description(described only)"))
        assert(descriptor.getElementName(0) == "property")
    }

    private fun Annotation.rendered(): String = when (this) {
        is Title -> "Title($value)"
        is Description -> "Description($value)"
        is Default -> "Default($value)"
        is Examples -> "Examples(${values.joinToString()})"
        is SchemaDeprecated -> "SchemaDeprecated"
        is ReadOnly -> "ReadOnly"
        is WriteOnly -> "WriteOnly"
        is MinLength -> "MinLength($value)"
        is MaxLength -> "MaxLength($value)"
        is Pattern -> "Pattern($value)"
        is Format -> "Format($value)"
        is Encoding -> "Encoding($value)"
        is ContentMediaType -> "ContentMediaType($value)"
        is Min -> "Min($value, exclusive = $exclusive)"
        is Max -> "Max($value, exclusive = $exclusive)"
        is MultipleOf -> "MultipleOf($value)"
        is ItemTitle -> "ItemTitle($value)"
        is ItemDescription -> "ItemDescription($value)"
        is MinItems -> "MinItems($value)"
        is MaxItems -> "MaxItems($value)"
        is UniqueItems -> "UniqueItems"
        is MinProperties -> "MinProperties($value)"
        is MaxProperties -> "MaxProperties($value)"
        is KeyPattern -> "KeyPattern($value)"
        else -> "not of this module: $this"
    }

}
