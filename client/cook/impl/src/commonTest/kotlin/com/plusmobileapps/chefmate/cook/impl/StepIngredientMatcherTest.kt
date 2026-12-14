@file:Suppress("FunctionName")

package com.plusmobileapps.chefmate.cook.impl

import io.kotest.matchers.shouldBe
import kotlin.test.Test

class StepIngredientMatcherTest {

    private val carbonara =
        listOf(
            "200g **spaghetti**",
            "100g _guanciale_",
            "2 large eggs",
            "50g pecorino romano",
            "Freshly cracked **black pepper**",
            "Salt",
        )

    @Test
    fun When_step_names_ingredients_Then_they_match_in_list_order() {
        StepIngredientMatcher.match(
            "Whisk eggs and pecorino in a bowl with plenty of black pepper.",
            carbonara,
        ) shouldBe listOf(2, 3, 4)
    }

    @Test
    fun When_step_uses_singular_of_a_plural_ingredient_Then_matches() {
        StepIngredientMatcher.match("Crack one egg into the pan.", carbonara) shouldBe listOf(2)
    }

    @Test
    fun When_step_mentions_no_ingredient_Then_no_match() {
        StepIngredientMatcher.match("Preheat the oven to 180°C.", carbonara) shouldBe emptyList()
    }

    @Test
    fun When_ingredient_has_prep_words_after_a_comma_Then_they_are_ignored() {
        // "chopped" is in the step but only describes the onion; the garlic line isn't mentioned.
        val ingredients = listOf("1 onion, finely chopped", "2 cloves garlic, minced")
        StepIngredientMatcher.match("Add the chopped onions.", ingredients) shouldBe listOf(0)
    }

    @Test
    fun When_step_has_a_one_letter_typo_Then_still_matches() {
        StepIngredientMatcher.match("Add the tomatos.", listOf("3 ripe tomatoes")) shouldBe
            listOf(0)
    }

    @Test
    fun When_ingredient_line_is_a_section_header_Then_never_matched() {
        val ingredients = listOf("For the sauce:", "1 cup tomato sauce")
        StepIngredientMatcher.match("Simmer the sauce.", ingredients) shouldBe listOf(1)
    }

    @Test
    fun When_descriptor_shared_with_step_Then_not_a_match() {
        // Colors and sizes don't name an ingredient: "red" alone mustn't pull in the bell pepper.
        val ingredients = listOf("1 large red bell pepper", "1 cup red wine")
        StepIngredientMatcher.match("Deglaze with the wine.", ingredients) shouldBe listOf(1)
    }

    @Test
    fun When_name_words_extracted_Then_amounts_units_and_parentheticals_dropped() {
        StepIngredientMatcher.nameWords("1 ½ cups (190g) all-purpose flour, sifted") shouldBe
            listOf("flour")
    }
}
