package com.plusmobileapps.chefmate.cook.timer

import com.plusmobileapps.chefmate.cook.cookModeLines
import com.plusmobileapps.chefmate.recipe.data.IngredientSection

/**
 * How Cook Mode splits a recipe's directions into lines. Shared by the Compose screen, the SwiftUI
 * screen (through `RecipeTextFormatter`), and the BLoC so a line index means the same step
 * everywhere a timer is keyed by it.
 */
object CookDirections {
    /**
     * Display lines of [directions]: [cookModeLines], so a timer's line index is also the
     * step-by-step walkthrough's step index.
     */
    fun lines(directions: String): List<String> = cookModeLines(directions)

    /**
     * 1-based step number of line [index] in [lines]; section headers ("For the sauce:") don't
     * count.
     */
    fun stepNumber(lines: List<String>, index: Int): Int =
        lines.take(index + 1).count { !IngredientSection.isHeader(it) }.coerceAtLeast(1)
}
