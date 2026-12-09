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
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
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
    @SerialName("search: flights/v2 with a name far longer than the sixty-four characters accepted")
    @Suppress("unused") // it is used to generate schema
    class SearchFlights(val destination: String)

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
        val long = toolNameOf<SearchFlights>()
        val nullable = serializer<GetWeather?>().descriptor.toolName

        // then
        assert(long == "search__flights_v2_with_a_name_far_longer_than_the_sixty-four_ch")
        assert(long.length == 64)
        assert(nullable == "get_weather")
        assert(toolNameOf<GetWeather>() == "get_weather")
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
