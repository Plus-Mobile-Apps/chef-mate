package com.plusmobileapps.chefmate.recipe.data.testing

import com.plusmobileapps.chefmate.recipe.data.OnDeviceStepIngredientDetector
import com.plusmobileapps.chefmate.recipe.data.StepIngredientDetector

/**
 * Test [StepIngredientDetector]. Returns [response] (or throws [error] if set) and records every
 * request's steps in [calls] for assertions.
 */
class FakeStepIngredientDetector(var response: List<List<Int>> = emptyList()) :
    StepIngredientDetector {

    val calls = mutableListOf<List<String>>()
    var error: Throwable? = null

    override suspend fun detect(
        ingredientLines: List<String>,
        steps: List<String>,
    ): List<List<Int>> {
        calls.add(steps)
        error?.let { throw it }
        return response
    }
}

/**
 * Test [OnDeviceStepIngredientDetector]: a [FakeStepIngredientDetector] that can be unavailable.
 */
class FakeOnDeviceStepIngredientDetector(
    var available: Boolean = false,
    response: List<List<Int>> = emptyList(),
) : OnDeviceStepIngredientDetector {

    private val delegate = FakeStepIngredientDetector(response)

    val calls: MutableList<List<String>>
        get() = delegate.calls

    var response: List<List<Int>>
        get() = delegate.response
        set(value) {
            delegate.response = value
        }

    var error: Throwable?
        get() = delegate.error
        set(value) {
            delegate.error = value
        }

    override suspend fun isAvailable(): Boolean = available

    override suspend fun detect(ingredientLines: List<String>, steps: List<String>) =
        delegate.detect(ingredientLines, steps)
}
