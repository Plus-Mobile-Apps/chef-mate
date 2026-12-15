package com.plusmobileapps.chefmate.aichat.impl

import com.plusmobileapps.chefmate.di.AppScope
import com.plusmobileapps.chefmate.recipe.data.OnDeviceStepIngredientDetector
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding

/**
 * Asks the device's own [OnDeviceLanguageModel] which ingredients each step uses. Same question as
 * the cloud [GeminiStepIngredientDetector] ([StepIngredientPrompt]), but on-device models take no
 * response schema, so the prompt spells out the JSON shape instead.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding = binding<OnDeviceStepIngredientDetector>())
class OnDeviceStepIngredientDetectorImpl(private val model: OnDeviceLanguageModel) :
    OnDeviceStepIngredientDetector {

    override suspend fun isAvailable(): Boolean = model.isAvailable()

    override suspend fun detect(
        ingredientLines: List<String>,
        steps: List<String>,
    ): List<List<Int>> {
        if (steps.isEmpty()) return emptyList()
        val ingredientIndexes = StepIngredientPrompt.ingredientIndexes(ingredientLines)
        if (ingredientIndexes.isEmpty()) return steps.map { emptyList() }
        val answer =
            model.generate(
                StepIngredientPrompt.prompt(
                    ingredientLines,
                    ingredientIndexes,
                    steps,
                    describeJson = true,
                ),
            )
        return StepIngredientPrompt.parse(answer, ingredientIndexes, steps.size)
    }
}
