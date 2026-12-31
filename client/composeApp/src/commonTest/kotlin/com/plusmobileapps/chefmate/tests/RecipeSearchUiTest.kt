package com.plusmobileapps.chefmate.tests

import androidx.compose.ui.test.ExperimentalTestApi
import com.plusmobileapps.chefmate.fixtures.TestRecipes
import com.plusmobileapps.chefmate.harness.runRootBlocTest
import com.plusmobileapps.chefmate.recipe.list.robots.recipeList
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class RecipeSearchUiTest {

    @Test
    fun cancelling_search_clears_the_recipe_name_filter() = runRootBlocTest {
        recipeList()
            .openSearch()
            .typeSearch("no recipe has this name")
            .awaitRecipeNotListed(TestRecipes.fullyPopulated.title)
            .cancelSearch()
            .assertRecipeIsDisplayed(TestRecipes.fullyPopulated.title)
    }
}
