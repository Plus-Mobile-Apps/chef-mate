package com.plusmobileapps.chefmate.cook.timer

import com.plusmobileapps.chefmate.recipe.data.IngredientSection
import com.plusmobileapps.chefmate.ui.text.withoutLineBreakTags

/**
 * How Cook Mode splits a recipe's directions into lines. Shared by the Compose screen, the SwiftUI
 * screen (through `RecipeTextFormatter`), and the BLoC so a line index means the same step
 * everywhere a timer is keyed by it.
 */
object CookDirections {
    /**
     * Display lines of [directions], dropping blanks and stray `<br>` tags from older builds (see
     * [withoutLineBreakTags]).
     */
    fun lines(directions: String): List<String> =
        directions.withoutLineBreakTags().split("\n").filter { it.isNotBlank() }

    /**
     * 1-based step number of line [index] in [lines]; section headers ("For the sauce:") don't
     * count.
     */
    fun stepNumber(lines: List<String>, index: Int): Int =
        lines.take(index + 1).count { !IngredientSection.isHeader(it) }.coerceAtLeast(1)
}
