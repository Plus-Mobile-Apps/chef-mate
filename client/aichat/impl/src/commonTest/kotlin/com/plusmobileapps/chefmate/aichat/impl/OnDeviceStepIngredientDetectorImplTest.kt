package com.plusmobileapps.chefmate.aichat.impl

import io.kotest.assertions.throwables.shouldThrowAny
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class OnDeviceStepIngredientDetectorImplTest {

    private val ingredients = listOf("For the batter:", "2 eggs", "1 cup milk")
    private val steps = listOf("Preheat the oven.", "Whisk the eggs and milk.")

    private class FakeModel(var answer: String, var available: Boolean = true) :
        OnDeviceLanguageModel {
        var lastPrompt: String? = null

        override suspend fun isAvailable() = available

        override suspend fun generate(prompt: String): String {
            lastPrompt = prompt
            return answer
        }
    }

    @Test
    fun detect_asks_for_json_and_reads_a_fenced_answer() = runTest {
        val model =
            FakeModel(
                "Here you go:\n```json\n" +
                    """{"steps":[{"step":0,"ingredients":[]},{"step":1,"ingredients":[2,1]}]}""" +
                    "\n```",
            )

        OnDeviceStepIngredientDetectorImpl(model).detect(ingredients, steps) shouldBe
            listOf(emptyList(), listOf(1, 2))
        model.lastPrompt!! shouldContain "Answer with only JSON"
        model.lastPrompt!! shouldContain "[1] 2 eggs"
    }

    @Test
    fun detect_drops_header_and_made_up_indexes() = runTest {
        val model = FakeModel("""{"steps":[{"step":1,"ingredients":[0,2,7]}]}""")

        OnDeviceStepIngredientDetectorImpl(model).detect(ingredients, steps) shouldBe
            listOf(emptyList(), listOf(2))
    }

    @Test
    fun detect_throws_when_the_answer_has_no_json() = runTest {
        val model = FakeModel("I can't help with that.")

        shouldThrowAny { OnDeviceStepIngredientDetectorImpl(model).detect(ingredients, steps) }
    }

    @Test
    fun isAvailable_follows_the_model() = runTest {
        OnDeviceStepIngredientDetectorImpl(FakeModel("", available = false)).isAvailable() shouldBe
            false
    }
}
