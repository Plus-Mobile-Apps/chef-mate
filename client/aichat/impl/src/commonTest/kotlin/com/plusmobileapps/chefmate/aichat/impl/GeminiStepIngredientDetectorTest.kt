package com.plusmobileapps.chefmate.aichat.impl

import com.plusmobileapps.chefmate.aichat.impl.di.AiChatFunctionConfig
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlin.test.Test
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

class GeminiStepIngredientDetectorTest {

    private var lastRequestBody: String? = null
    private var requestCount = 0

    private val ingredients = listOf("For the sauce:", "2 eggs", "1 cup milk", "Salt")
    private val steps = listOf("Preheat the oven.", "Whisk the eggs and milk.", "Season.")

    @Test
    fun detect_numbers_ingredients_by_index_and_maps_each_step() = runTest {
        val detector =
            detectorReturning(
                """{"steps":[{"step":1,"ingredients":[2,1]},{"step":2,"ingredients":[3]},""" +
                    """{"step":0,"ingredients":[]}]}""",
            )

        detector.detect(ingredients, steps) shouldBe listOf(emptyList(), listOf(1, 2), listOf(3))

        val body = lastRequestBody!!
        body shouldContain "[1] 2 eggs"
        body shouldContain "[1] Whisk the eggs and milk."
        body shouldContain "responseSchema"
        // Section headers aren't offered to the model.
        body shouldNotContain "For the sauce"
    }

    @Test
    fun detect_drops_made_up_and_header_indexes_and_fills_missing_steps() = runTest {
        val detector = detectorReturning("""{"steps":[{"step":1,"ingredients":[0,1,1,9]}]}""")

        detector.detect(ingredients, steps) shouldBe listOf(emptyList(), listOf(1), emptyList())
    }

    @Test
    fun detect_without_steps_makes_no_request() = runTest {
        val detector = detectorReturning("{}")

        detector.detect(ingredients, emptyList()) shouldBe emptyList()
        requestCount shouldBe 0
    }

    @Test
    fun detect_throws_when_the_function_fails() = runTest {
        val detector = detectorReturning("{}", status = HttpStatusCode.ServiceUnavailable)

        shouldThrow<GeminiException> { detector.detect(ingredients, steps) }
    }

    private fun detectorReturning(
        stepsJson: String,
        status: HttpStatusCode = HttpStatusCode.OK,
    ): GeminiStepIngredientDetector {
        val envelope = buildJsonObject {
            putJsonArray("candidates") {
                addJsonObject {
                    putJsonObject("content") {
                        put("role", "model")
                        putJsonArray("parts") { addJsonObject { put("text", stepsJson) } }
                    }
                }
            }
        }
        val engine = MockEngine { request ->
            requestCount++
            lastRequestBody = (request.body as TextContent).text
            respond(
                content = envelope.toString(),
                status = status,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val client =
            HttpClient(engine) {
                install(ContentNegotiation) {
                    json(
                        Json {
                            ignoreUnknownKeys = true
                            encodeDefaults = false
                        },
                    )
                }
            }
        return GeminiStepIngredientDetector(client, FakeConfig)
    }

    private object FakeConfig : AiChatFunctionConfig {
        override val functionUrl = "https://test.supabase.co/functions/v1/ai-chat"
        override val anonKey = "test-anon-key"

        override fun accessToken() = "test-access-token"
    }
}
