package com.plusmobileapps.chefmate.cook.data

/**
 * How far the cook has got through one recipe in cook mode, saved with its cooking session.
 *
 * @property currentStep 0-based index of the direction step being cooked. A value equal to the
 *   number of steps means the recipe is done (cook mode shows its Done screen).
 * @property crossedOutIngredients indexes of the ingredient lines the cook has struck out.
 */
data class CookingProgress(
    val currentStep: Int = 0,
    val crossedOutIngredients: Set<Int> = emptySet(),
)
