package com.plusmobileapps.chefmate.cook

import com.plusmobileapps.chefmate.recipe.data.IngredientSection
import com.plusmobileapps.chefmate.ui.text.withoutLineBreakTags

/**
 * Splits stored recipe text (ingredients or directions) into the lines cook mode shows, dropping
 * blanks and the stray `<br>` tags recipes edited by an older build may still carry. Each direction
 * line is one step of the guided walkthrough, and ingredient cross-offs are saved by line index, so
 * the BLoC and the screen must split the same way: both go through this.
 */
fun cookModeLines(text: String): List<String> =
    text.withoutLineBreakTags().split("\n").filter { it.isNotBlank() }

/**
 * Indexes into [ingredientLines] (as split by [cookModeLines]) of the lines mise en place walks
 * through: every ingredient, skipping section headers such as "For the sauce:".
 */
fun cookModePrepIngredients(ingredientLines: List<String>): List<Int> =
    ingredientLines.indices.filterNot { IngredientSection.isHeader(ingredientLines[it]) }
