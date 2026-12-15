package com.plusmobileapps.chefmate.recipe.data

/**
 * Works out which ingredients each direction step uses, so step-by-step cook mode can list them on
 * the step card.
 *
 * Bound to the cloud (Gemini, through the `ai-chat` edge function) detector in `aichat/impl`;
 * [OnDeviceStepIngredientDetector] is the on-device one. Lives in the public layer (like
 * [RecipeImageExtractor]) so cook mode can inject it without depending on another `impl` module.
 */
interface StepIngredientDetector {
    /**
     * Returns one entry per step in [steps], in order: the indexes into [ingredientLines] that the
     * step uses, ascending. A step that uses no ingredient (e.g. "Preheat the oven") gets an empty
     * list. Throws when the detection fails, so callers can fall back to another strategy.
     */
    suspend fun detect(ingredientLines: List<String>, steps: List<String>): List<List<Int>>
}

/**
 * A [StepIngredientDetector] that runs on the device's own language model (Gemini Nano on Android,
 * Apple Foundation Models on iOS): free, private and offline, but missing on many devices.
 */
interface OnDeviceStepIngredientDetector : StepIngredientDetector {
    /** Whether this device's model is downloaded and ready to answer right now. */
    suspend fun isAvailable(): Boolean
}
