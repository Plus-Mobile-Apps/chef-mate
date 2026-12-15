package com.plusmobileapps.chefmate.aichat.impl

import com.plusmobileapps.chefmate.aichat.impl.di.AiChatFunctionConfig
import com.plusmobileapps.chefmate.aichat.impl.di.GeminiHttpClient
import com.plusmobileapps.chefmate.di.AppScope
import com.plusmobileapps.chefmate.recipe.data.StepIngredientDetector
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.headers
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject

/**
 * Asks cloud Gemini which ingredients each direction step uses, in one structured-output request
 * for the whole recipe. Goes through the same `ai-chat` Supabase Edge Function as the recipe
 * extractor.
 *
 * The question and how its answer is read are shared with [OnDeviceStepIngredientDetectorImpl], in
 * [StepIngredientPrompt]; this one adds a response schema, which only the cloud model takes.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding = binding<StepIngredientDetector>())
class GeminiStepIngredientDetector(
    @GeminiHttpClient private val httpClient: HttpClient,
    private val functionConfig: AiChatFunctionConfig,
) : StepIngredientDetector {

    override suspend fun detect(
        ingredientLines: List<String>,
        steps: List<String>,
    ): List<List<Int>> {
        if (steps.isEmpty()) return emptyList()
        val ingredientIndexes = StepIngredientPrompt.ingredientIndexes(ingredientLines)
        if (ingredientIndexes.isEmpty()) return steps.map { emptyList() }

        val prompt =
            StepIngredientPrompt.prompt(
                ingredientLines,
                ingredientIndexes,
                steps,
                describeJson = false,
            )
        val request =
            ChatRequest(
                stream = false,
                contents = listOf(GeminiContent(role = "user", parts = listOf(GeminiPart(prompt)))),
                generationConfig = generationConfig,
            )
        val token = functionConfig.accessToken()
        val response =
            httpClient.post(functionConfig.functionUrl) {
                contentType(ContentType.Application.Json)
                headers {
                    append("apikey", functionConfig.anonKey)
                    append(HttpHeaders.Authorization, "Bearer $token")
                }
                setBody(request)
            }
        if (!response.status.isSuccess()) {
            throw GeminiException("REQUEST_FAILED (${response.status.value})")
        }
        val payload =
            response
                .body<GeminiResponse>()
                .candidates
                ?.firstOrNull()
                ?.content
                ?.parts
                ?.firstOrNull()
                ?.text ?: throw GeminiException("EMPTY_RESPONSE")
        return StepIngredientPrompt.parse(payload, ingredientIndexes, steps.size)
    }

    @Serializable
    private data class ChatRequest(
        val stream: Boolean,
        val contents: List<GeminiContent>,
        val generationConfig: JsonObject,
    )

    @Serializable private data class GeminiContent(val role: String, val parts: List<GeminiPart>)

    @Serializable private data class GeminiPart(val text: String? = null)

    @Serializable private data class GeminiResponse(val candidates: List<GeminiCandidate>? = null)

    @Serializable private data class GeminiCandidate(val content: GeminiContent? = null)

    private companion object {
        val generationConfig: JsonObject = buildJsonObject {
            put("responseMimeType", JsonPrimitive("application/json"))
            // Matching is a lookup, not creative writing: keep the answer stable between calls.
            put("temperature", JsonPrimitive(0))
            put(
                "responseSchema",
                buildJsonObject {
                    put("type", JsonPrimitive("OBJECT"))
                    put(
                        "properties",
                        buildJsonObject {
                            put(
                                "steps",
                                buildJsonObject {
                                    put("type", JsonPrimitive("ARRAY"))
                                    put("items", stepSchema())
                                },
                            )
                        },
                    )
                    put("required", buildJsonArray { add(JsonPrimitive("steps")) })
                },
            )
        }

        fun stepSchema(): JsonObject = buildJsonObject {
            put("type", JsonPrimitive("OBJECT"))
            put(
                "properties",
                buildJsonObject {
                    put(
                        "step",
                        buildJsonObject {
                            put("type", JsonPrimitive("INTEGER"))
                            put("description", JsonPrimitive("The step's number."))
                        },
                    )
                    put(
                        "ingredients",
                        buildJsonObject {
                            put("type", JsonPrimitive("ARRAY"))
                            put("items", buildJsonObject { put("type", JsonPrimitive("INTEGER")) })
                            put(
                                "description",
                                JsonPrimitive("Numbers of the ingredients this step uses."),
                            )
                        },
                    )
                },
            )
            put(
                "required",
                buildJsonArray {
                    add(JsonPrimitive("step"))
                    add(JsonPrimitive("ingredients"))
                },
            )
        }
    }
}
