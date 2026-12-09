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


package com.xemantic.json.schema.llm

import com.xemantic.json.schema.JsonSchema
import com.xemantic.json.schema.Schema
import com.xemantic.kotlin.test.sameAs
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.encodeToJsonElement
import org.intellij.lang.annotations.Language

private val prettyJson = Json {
    prettyPrint = true
}

internal fun schema(@Language("json") json: String): JsonSchema = Json.decodeFromString<Schema>(json) as JsonSchema

/**
 * Asserts that this schema is encoded as the [expected] JSON, regardless of the order of the keywords.
 */
internal infix fun Schema.sameAsSchema(@Language("json") expected: String) {
    val actual = Json.encodeToJsonElement<Schema>(this)
    actual.normalized() sameAs Json.parseToJsonElement(expected).normalized()
}

private fun JsonElement.normalized(): String = prettyJson.encodeToString(sorted())

private fun JsonElement.sorted(): JsonElement = when (this) {
    is JsonObject -> JsonObject(entries.sortedBy { it.key }.associate { it.key to it.value.sorted() })
    is JsonArray -> JsonArray(map { it.sorted() })
    else -> this
}
