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
import com.xemantic.json.schema.JsonType
import com.xemantic.json.schema.annotation.Description
import com.xemantic.json.schema.copy
import com.xemantic.json.schema.generator.JsonSchemaGenerator
import com.xemantic.kotlin.data.api.DataApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.serializer

/**
 * The definition of a tool an LLM can use: what every API of tool use (function calling) asks for,
 * each in an envelope of its own, which the SDK of the API writes.
 *
 * It is created from a [Serializable] class with [toolDefinitionOf],
 * and it keeps the [inputSchema] and the [strict] flag together, as they have to agree:
 * [adaptedTo] sets both for a [ToolSchemaProfile].
 *
 * @property name the name of the tool.
 * @property description the description of what the tool does, and when to use it.
 * @property inputSchema the schema of the input of the tool, an object.
 * @property strict whether the provider is asked to guarantee an input valid against the [inputSchema],
 *   which it does only for a schema it accepts in its strict mode.
 */
@DataApi
public class ToolDefinition(
    public val name: String,
    public val description: String? = null,
    public val inputSchema: JsonSchema,
    public val strict: Boolean = false
)

/**
 * Adapts the [ToolDefinition.inputSchema] to what the [profile] accepts,
 * and sets the [ToolDefinition.strict] flag to the one of the profile.
 *
 * @throws IllegalArgumentException if the schema cannot be adapted, see [JsonSchema.adaptedTo].
 */
public fun ToolDefinition.adaptedTo(profile: ToolSchemaProfile): ToolDefinition {
    val adapted = inputSchema.adaptedTo(profile)
    return copy {
        inputSchema = adapted
        strict = profile.strict
    }
}

/**
 * Defines a tool whose input is the class described by the [descriptor]:
 *
 * - the name of the tool is the [toolName] of the class, so the one of its [SerialName],
 * - the description of the tool is the [Description] of the class, which is taken out of the schema,
 * - the schema of the input is the one this generator generates for the class, with all its other annotations.
 *
 * @param descriptor the serial descriptor of the class.
 * @param name the name of the tool, replacing the one of the class.
 * @param description the description of the tool, replacing the one of the class.
 * @throws IllegalArgumentException if the class cannot be described, or if it is not a single class of its own:
 *   the input of a tool is an object, which a sealed class, a nullable class, or a primitive type is not.
 */
public fun JsonSchemaGenerator.toolDefinitionOf(
    descriptor: SerialDescriptor,
    name: String? = null,
    description: String? = null
): ToolDefinition {
    val schema = schemaOf(descriptor)
    require(schema.type == setOf(JsonType.Object) && schema.oneOf == null) {
        "The input of a tool must be a single class, which '${descriptor.serialName}' is not"
    }
    return ToolDefinition {
        this.name = name ?: descriptor.toolName
        this.description = description ?: schema.description
        inputSchema = schema.copy { this.description = null }
    }
}

/**
 * Defines a tool whose input is the class [T], see the overload taking a [SerialDescriptor].
 */
public inline fun <reified T> JsonSchemaGenerator.toolDefinitionOf(
    name: String? = null,
    description: String? = null
): ToolDefinition = toolDefinitionOf(
    configuration.serializersModule.serializer<T>().descriptor,
    name,
    description
)

/**
 * Defines a tool whose input is the class [T], with the default [JsonSchemaGenerator].
 *
 * The schema describes what the `Json` format decodes,
 * so use a generator created from the `Json` decoding the input of the tool, if it is not the default one.
 */
public inline fun <reified T> toolDefinitionOf(
    name: String? = null,
    description: String? = null
): ToolDefinition = JsonSchemaGenerator.toolDefinitionOf<T>(name, description)

/**
 * The name of the tool whose input is the class [T], see [SerialDescriptor.toolName].
 *
 * The serializer of the class is looked up in the serializers module of this generator, like in [toolDefinitionOf].
 */
public inline fun <reified T> JsonSchemaGenerator.toolNameOf(): String =
    configuration.serializersModule.serializer<T>().descriptor.toolName

/**
 * The name of the tool whose input is the class [T], with the default [JsonSchemaGenerator], see [SerialDescriptor.toolName].
 */
public inline fun <reified T> toolNameOf(): String = JsonSchemaGenerator.toolNameOf<T>()

/**
 * The name of the tool whose input is the class of this descriptor: its serial name,
 * so the one given with [SerialName], e.g. `get_weather`, made a name the LLM APIs accept —
 * at most 64 letters, digits, underscores and hyphens.
 *
 * A character which is not accepted becomes an underscore,
 * so the default serial name `com.example.GetWeather` becomes `com_example_GetWeather`.
 * A longer name is never cut, as two classes of one package would get the same name:
 *
 * @throws IllegalArgumentException if the name has more than 64 characters —
 *   name the class with [SerialName], or pass the name to [toolDefinitionOf].
 */
public val SerialDescriptor.toolName: String
    get() {
        val name = serialName
            .trimEnd('?', '$')
            .map { if (it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '_' || it == '-') it else '_' }
            .joinToString("")
        require(name.length <= MAX_TOOL_NAME_LENGTH) {
            "The tool name '$name' has ${name.length} characters, while the LLM APIs accept at most $MAX_TOOL_NAME_LENGTH: " +
                "name the class with @SerialName, or pass the name of the tool"
        }
        return name
    }

private const val MAX_TOOL_NAME_LENGTH = 64
