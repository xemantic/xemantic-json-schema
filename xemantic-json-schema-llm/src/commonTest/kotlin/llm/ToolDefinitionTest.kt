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
import com.xemantic.json.schema.annotation.Description
import com.xemantic.json.schema.annotation.MinLength
import com.xemantic.json.schema.annotation.Title
import com.xemantic.json.schema.generator.JsonSchemaGenerator
import com.xemantic.kotlin.test.assert
import com.xemantic.kotlin.test.be
import com.xemantic.kotlin.test.have
import com.xemantic.kotlin.test.sameAsJson
import com.xemantic.kotlin.test.should
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.descriptors.element
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.serializer
import kotlin.test.Test
import kotlin.test.assertFailsWith

class ToolDefinitionTest {

    @Serializable
    @SerialName("get_weather")
    @Title("Weather")
    @Description("Returns the weather of a city")
    @Suppress("unused") // it is used to generate schema
    class GetWeather(
        @Description("The name of the city")
        @MinLength(1)
        val city: String,
        val unit: String = "celsius"
    )

    @Serializable
    @Suppress("unused") // it is used to generate schema
    class Ping(val host: String)

    @Serializable
    @SerialName("search: flights/v2")
    @Suppress("unused") // it is used to generate schema
    class SearchFlights(val destination: String)

    @Serializable
    @SerialName("com.example.application.feature.tools.weather.internal.GetWeatherForecast")
    @Suppress("unused") // it is used to generate schema
    class TooLong(val city: String)

    /** A class which is serializable only through the module of a generator. */
    class Stamp(val value: String)

    object StampSerializer : KSerializer<Stamp> {

        override val descriptor: SerialDescriptor = buildClassSerialDescriptor("stamp") {
            element<String>("value")
        }

        override fun serialize(encoder: Encoder, value: Stamp) {
            throw UnsupportedOperationException()
        }

        override fun deserialize(decoder: Decoder): Stamp = throw UnsupportedOperationException()

    }

    @Serializable
    @SerialName("shape")
    sealed interface Shape {

        @Serializable
        @SerialName("circle")
        @Suppress("unused") // it is used to generate schema
        class Circle(val radius: Double) : Shape

    }

    @Test
    fun `should define a tool from the annotations of a class`() {
        // when
        val tool = toolDefinitionOf<GetWeather>()

        // then
        tool should {
            have(name == "get_weather")
            have(description == "Returns the weather of a city")
            have(!strict)
            inputSchema.toString() sameAsJson  """
                {
                  "type": "object",
                  "title": "Weather",
                  "properties": {
                    "city": {
                      "type": "string",
                      "description": "The name of the city",
                      "minLength": 1
                    },
                    "unit": {
                      "type": "string"
                    }
                  },
                  "required": [
                    "city"
                  ]
                }
            """.trimIndent()
        }
    }

    @Test
    fun `should prefer the given name and description over the ones of the class`() {
        // when
        val tool = toolDefinitionOf<GetWeather>(name = "weather", description = "Tells the weather")

        // then
        tool should {
            have(name == "weather")
            have(description == "Tells the weather")
            have(inputSchema.description == null)
        }
    }

    @Test
    fun `should define a tool without a description for a class without one`() {
        // when
        val tool = toolDefinitionOf<Ping>()

        // then
        tool should {
            assert(name == "com_xemantic_json_schema_llm_ToolDefinitionTest_Ping")
            assert(description == null)
        }

    }

    @Test
    fun `should define a tool with the generator it is called on`() {
        // given
        val generator = JsonSchemaGenerator { additionalProperties = false }

        // when
        val tool = generator.toolDefinitionOf<Ping>()

        // then
        assert(tool.inputSchema.additionalProperties == Schema.False)
    }

    @Test
    fun `should name a tool with the characters the LLM APIs accept`() {
        // when
        val spaced = toolNameOf<SearchFlights>()
        val nullable = serializer<GetWeather?>().descriptor.toolName

        // then
        assert(spaced == "search__flights_v2")
        assert(nullable == "get_weather")
        assert(toolNameOf<GetWeather>() == "get_weather")
    }

    @Test
    fun `should fail to name a tool with more characters than the LLM APIs accept`() {
        assertFailsWith<IllegalArgumentException> {
            toolNameOf<TooLong>()
        } should {
            have(
                message == "The tool name 'com_example_application_feature_tools_weather_internal_GetWeatherForecast' " +
                    "has 73 characters, while the LLM APIs accept at most 64: name the class with @SerialName, or pass the name of the tool"
            )
        }
    }

    @Test
    fun `should define a tool of a given name for a class whose own name is too long`() {
        assert(toolDefinitionOf<TooLong>(name = "get_weather_forecast").name == "get_weather_forecast")
    }

    @Test
    fun `should name a tool with the serializers module of the generator`() {
        // given
        val generator = JsonSchemaGenerator {
            serializersModule = SerializersModule { contextual(Stamp::class, StampSerializer) }
        }

        // when
        val name = generator.toolNameOf<Stamp>()

        // then
        assert(name == "stamp")
    }

    @Test
    fun `should fail to define a tool whose input is not a single class`() {
        // when
        val sealed = assertFailsWith<IllegalArgumentException> { toolDefinitionOf<Shape>() }
        val nullable = assertFailsWith<IllegalArgumentException> { toolDefinitionOf<GetWeather?>() }
        val primitive = assertFailsWith<IllegalArgumentException> { toolDefinitionOf<String>() }

        // then
        assert(sealed.message == "The input of a tool must be a single class, which 'shape' is not")
        assert(nullable.message == "The input of a tool must be a single class, which 'get_weather?' is not")
        assert(primitive.message == "The input of a tool must be a single class, which 'kotlin.String' is not")
    }

    @Test
    fun `should adapt the schema and set the strict flag for a strict profile`() {
        // given
        val tool = toolDefinitionOf<GetWeather>()

        // when
        val adapted = tool.adaptedTo(ToolSchemaProfile.CLAUDE_STRICT)

        // then
        adapted should {
            have(strict)
            have(name == "get_weather")
            have(description == "Returns the weather of a city")
            inputSchema should {
                have(additionalProperties == Schema.False)
                have(properties != null)
                properties!!["city"] should {
                    be<JsonSchema>()
                    have(description == "The name of the city (minimum length: 1)")
                }
            }
        }
    }

    @Test
    fun `should clear the strict flag for a profile which is not strict`() {
        // given
        val strict = toolDefinitionOf<GetWeather>().adaptedTo(ToolSchemaProfile.OPENAI_STRICT)

        // when
        val adapted = strict.adaptedTo(ToolSchemaProfile.PORTABLE)

        // then
        assert(!adapted.strict)
    }

}
