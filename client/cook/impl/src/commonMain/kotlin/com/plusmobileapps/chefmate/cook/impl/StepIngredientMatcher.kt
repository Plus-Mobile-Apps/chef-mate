package com.plusmobileapps.chefmate.cook.impl

import com.plusmobileapps.chefmate.recipe.data.IngredientSection
import com.plusmobileapps.chefmate.ui.text.parseListLine

/**
 * Finds the ingredients a direction step mentions, so the guided walkthrough can list them on the
 * step card.
 *
 * Matching is deliberately loose: each ingredient line is boiled down to its name words (amounts,
 * units, prep words like "chopped", sizes and colors dropped, along with anything after a comma or
 * in parentheses), and the ingredient matches when any of those words appears in the step. Plurals
 * are folded ("eggs" matches "egg") and longer words tolerate one typo. Showing an extra ingredient
 * costs little, while missing one sends the cook back to the list, so this leans towards matching.
 */
internal object StepIngredientMatcher {

    /** Indexes into [ingredientLines] of the ingredients [step] mentions, in list order. */
    fun match(step: String, ingredientLines: List<String>): List<Int> {
        val stepWords = words(plainText(step)).map(::singular).toSet()
        if (stepWords.isEmpty()) return emptyList()
        return ingredientLines.indices.filter { index ->
            val line = ingredientLines[index]
            !IngredientSection.isHeader(line) &&
                nameWords(line).any { word -> stepWords.any { matches(word, it) } }
        }
    }

    /** The words that name the ingredient in [line], singular and lowercase. */
    internal fun nameWords(line: String): List<String> {
        val name =
            plainText(line)
                .replace(PARENTHETICAL, " ")
                // "2 onions, finely chopped": the name comes before the first comma.
                .substringBefore(',')
        return words(name)
            .map(::singular)
            .filter { it.length >= MIN_WORD_LENGTH && it !in IGNORED_WORDS }
            .distinct()
    }

    private fun plainText(line: String): String = parseListLine(line).content.lowercase()

    private fun words(text: String): List<String> =
        WORD.findAll(text).map { it.value }.filter { it.any(Char::isLetter) }.toList()

    private fun matches(ingredientWord: String, stepWord: String): Boolean =
        ingredientWord == stepWord ||
            (ingredientWord.length >= FUZZY_MIN_LENGTH &&
                stepWord.length >= FUZZY_MIN_LENGTH &&
                withinOneEdit(ingredientWord, stepWord))

    /** Folds the common English plural endings: "tomatoes" → "tomato", "berries" → "berry". */
    internal fun singular(word: String): String =
        when {
            word.length <= 3 -> word
            word.endsWith("ies") -> word.dropLast(3) + "y"
            word.endsWith("oes") || word.endsWith("ches") || word.endsWith("shes") ->
                word.dropLast(2)
            word.endsWith("ss") -> word
            word.endsWith("s") -> word.dropLast(1)
            else -> word
        }

    /** True when [a] and [b] differ by at most one insertion, deletion or substitution. */
    private fun withinOneEdit(a: String, b: String): Boolean {
        if (kotlin.math.abs(a.length - b.length) > 1) return false
        var i = 0
        var j = 0
        var edits = 0
        while (i < a.length && j < b.length) {
            if (a[i] == b[j]) {
                i++
                j++
                continue
            }
            if (++edits > 1) return false
            when {
                a.length > b.length -> i++
                a.length < b.length -> j++
                else -> {
                    i++
                    j++
                }
            }
        }
        return edits + (a.length - i) + (b.length - j) <= 1
    }

    private val WORD = Regex("""[\p{L}\d'’]+""")
    private val PARENTHETICAL = Regex("""\([^)]*\)""")
    private const val MIN_WORD_LENGTH = 3
    private const val FUZZY_MIN_LENGTH = 5

    /** Words that describe an amount or preparation rather than name an ingredient. */
    private val IGNORED_WORDS =
        setOf(
                // units
                "cup",
                "tbsp",
                "tsp",
                "tablespoon",
                "teaspoon",
                "ounce",
                "lb",
                "lbs",
                "pound",
                "gram",
                "kg",
                "kilogram",
                "ml",
                "milliliter",
                "liter",
                "litre",
                "quart",
                "gallon",
                "pint",
                "can",
                "bottle",
                "package",
                "pkg",
                "bag",
                "bunch",
                "head",
                "clove",
                "stalk",
                "slice",
                "piece",
                "stick",
                "sprig",
                "pinch",
                "dash",
                "handful",
                "jar",
                "box",
                "container",
                "inch",
                "packet",
                "envelope",
                // sizes, amounts and connecting words
                "large",
                "medium",
                "small",
                "whole",
                "half",
                "and",
                "for",
                "the",
                "with",
                "plus",
                "more",
                "about",
                "optional",
                "taste",
                "into",
                "each",
                "few",
                "some",
                "extra",
                "divided",
                "serving",
                "garnish",
                "other",
                "any",
                "your",
                "favorite",
                "such",
                // colors
                "red",
                "green",
                "yellow",
                "white",
                "black",
                "brown",
                "orange",
                "purple",
                // preparation and kind
                "chopped",
                "diced",
                "minced",
                "sliced",
                "grated",
                "shredded",
                "crushed",
                "ground",
                "fresh",
                "freshly",
                "dried",
                "frozen",
                "thawed",
                "canned",
                "cooked",
                "uncooked",
                "raw",
                "softened",
                "melted",
                "cold",
                "warm",
                "hot",
                "room",
                "temperature",
                "peeled",
                "seeded",
                "trimmed",
                "rinsed",
                "drained",
                "packed",
                "loosely",
                "firmly",
                "finely",
                "roughly",
                "coarsely",
                "thinly",
                "thickly",
                "cubed",
                "halved",
                "quartered",
                "beaten",
                "lightly",
                "sifted",
                "unsalted",
                "salted",
                "boneless",
                "skinless",
                "virgin",
                "all",
                "purpose",
                "baking",
                "kosher",
                "sea",
                "low",
                "sodium",
                "fat",
                "free",
                "reduced",
                "plain",
                "light",
                "dark",
                "heavy",
                "organic",
                "ripe",
                "store",
                "bought",
                "homemade",
                "good",
                "quality",
                "size",
                "sized",
                "bite",
                "pieces",
                "inches",
            )
            .map(::singular)
            .toSet()
}
