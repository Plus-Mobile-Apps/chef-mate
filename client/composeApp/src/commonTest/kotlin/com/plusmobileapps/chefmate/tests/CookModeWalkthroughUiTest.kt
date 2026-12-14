package com.plusmobileapps.chefmate.tests

import androidx.compose.ui.test.ExperimentalTestApi
import com.plusmobileapps.chefmate.cook.robots.cookMode
import com.plusmobileapps.chefmate.fixtures.TestRecipes
import com.plusmobileapps.chefmate.harness.runRootBlocTest
import com.plusmobileapps.chefmate.recipe.core.robots.recipeDetail
import com.plusmobileapps.chefmate.recipe.list.robots.recipeList
import kotlin.test.Test

/**
 * The step-by-step cook mode layout. TestRecipes.fullyPopulated has four direction steps; the third
 * ("Whisk eggs and pecorino … black pepper") mentions three of its ingredients.
 */
@OptIn(ExperimentalTestApi::class)
class CookModeWalkthroughUiTest {

    @Test
    fun step_card_lists_the_ingredients_the_step_mentions() = runRootBlocTest {
        openCookMode()
        cookMode()
            .selectLayout("Step by step")
            .assertStepProgress("Step 1 of 4")
            .tapNext()
            .tapNext()
            .assertStepProgress("Step 3 of 4")
            .assertStepIngredient("2 large eggs")
            .assertStepIngredient("50g pecorino romano")
            .assertStepIngredient("Freshly cracked black pepper")
            .tapBack()
            .assertStepProgress("Step 2 of 4")
    }

    @Test
    fun reopening_cook_mode_resumes_at_the_saved_step() = runRootBlocTest {
        openCookMode()
        cookMode()
            .selectLayout("Step by step")
            .tapNext()
            .tapNext()
            .assertStepProgress("Step 3 of 4")
            .close()
            .awaitDismissed()

        recipeDetail().awaitDisplayed().tapCookMode()
        cookMode().awaitDisplayed().assertStepProgress("Step 3 of 4")
    }

    @Test
    fun finishing_from_the_done_screen_closes_cook_mode() = runRootBlocTest {
        openCookMode()
        cookMode()
            .selectLayout("Step by step")
            .tapNext()
            .tapNext()
            .tapNext()
            .assertStepProgress("Step 4 of 4")
            .tapNext()
            .awaitDoneScreen()
            .rate(4)
            .tapFinish()
            .awaitDismissed()
        recipeDetail().awaitDisplayed()
    }

    private fun androidx.compose.ui.test.ComposeUiTest.openCookMode() {
        recipeList().clickRecipe(TestRecipes.fullyPopulated.title)
        recipeDetail().awaitDisplayed().tapCookMode()
        cookMode().awaitDisplayed()
    }
}
