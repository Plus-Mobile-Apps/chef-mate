@file:Suppress("FunctionName")

package com.plusmobileapps.chefmate.cook.impl

import com.plusmobileapps.chefmate.recipe.data.testing.FakeOnDeviceStepIngredientDetector
import com.plusmobileapps.chefmate.recipe.data.testing.FakeStepIngredientDetector
import com.russhwolf.settings.MapSettings
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class AiStepIngredientsTest {

    private val cloudAnswer = listOf(listOf(0, 1), emptyList())
    private val onDeviceAnswer = listOf(listOf(0), emptyList())
    private val cloud = FakeStepIngredientDetector(cloudAnswer)
    private val onDevice = FakeOnDeviceStepIngredientDetector(response = onDeviceAnswer)
    private val settings = MapSettings()
    private val aiStepIngredients = AiStepIngredients(onDevice, cloud, settings)

    private val ingredients = listOf("2 eggs", "1 cup milk")
    private val steps = listOf("Whisk the eggs and milk.", "Preheat the oven.")

    private suspend fun ask(allowCloud: Boolean = true, steps: List<String> = this.steps) =
        aiStepIngredients.forRecipe(1L, ingredients, steps, allowCloud)

    @Test
    fun When_on_device_model_available_Then_it_answers_first() = runTest {
        onDevice.available = true

        ask() shouldBe onDeviceAnswer
        cloud.calls shouldBe emptyList()
    }

    @Test
    fun When_no_on_device_model_Then_cloud_answers() = runTest {
        ask() shouldBe cloudAnswer
        onDevice.calls shouldBe emptyList()
    }

    @Test
    fun When_on_device_answer_has_wrong_step_count_Then_cloud_answers() = runTest {
        onDevice.available = true
        onDevice.response = listOf(listOf(0))

        ask() shouldBe cloudAnswer
    }

    @Test
    fun When_cloud_not_allowed_and_no_on_device_model_Then_null() = runTest {
        ask(allowCloud = false) shouldBe null
        cloud.calls shouldBe emptyList()
    }

    @Test
    fun When_asked_twice_for_the_same_recipe_Then_models_asked_once() = runTest {
        ask()
        AiStepIngredients(onDevice, cloud, settings)
            .forRecipe(1L, ingredients, steps, true) shouldBe cloudAnswer

        cloud.calls.size shouldBe 1
    }

    @Test
    fun When_cached_Then_answered_even_without_cloud() = runTest {
        ask()

        ask(allowCloud = false) shouldBe cloudAnswer
    }

    @Test
    fun When_recipe_edited_Then_asked_again() = runTest {
        ask()
        ask(steps = listOf("Whisk.", "Bake."))

        cloud.calls.size shouldBe 2
    }

    @Test
    fun When_every_model_fails_Then_null_and_nothing_cached() = runTest {
        onDevice.available = true
        onDevice.error = IllegalStateException("bad JSON")
        cloud.error = IllegalStateException("offline")

        ask() shouldBe null
        settings.keys shouldBe emptySet()
    }

    @Test
    fun When_lines_split_differently_Then_hash_differs() {
        AiStepIngredients.contentHash(listOf("ab", "c"), emptyList()) shouldNotBe
            AiStepIngredients.contentHash(listOf("a", "bc"), emptyList())
    }
}
