package com.plusmobileapps.chefmate.tests

import androidx.compose.ui.test.ExperimentalTestApi
import com.plusmobileapps.chefmate.cook.robots.cookMode
import com.plusmobileapps.chefmate.di.TestApplicationComponent
import com.plusmobileapps.chefmate.featureflag.FeatureFlagRegistry
import com.plusmobileapps.chefmate.fixtures.TestRecipes
import com.plusmobileapps.chefmate.harness.runRootBlocTest
import com.plusmobileapps.chefmate.recipe.core.robots.recipeDetail
import com.plusmobileapps.chefmate.recipe.list.robots.recipeList
import kotlin.test.Test

/**
 * The step-by-step cook mode layout. TestRecipes.fullyPopulated has six ingredients and four
 * direction steps; the third step ("Whisk eggs and pecorino … black pepper") mentions three of the
 * ingredients. The walkthrough opens on mise en place, the ingredients one at a time.
 */
@OptIn(ExperimentalTestApi::class)
class CookModeWalkthroughUiTest {

    @Test
    fun mise_en_place_walks_the_ingredients_then_starts_the_steps() = runRootBlocTest { component ->
        openCookMode(component)
        cookMode()
            .selectLayout("Step by step")
            .assertPrepProgress("Mise en place · 1 of 6")
            .assertPrepIngredient("200g spaghetti")
            .tapNext()
            .tapNext()
            .assertPrepProgress("Mise en place · 3 of 6")
            .assertPrepIngredient("2 large eggs")
            .assertPrepUsedIn("Whisk eggs and pecorino in a bowl with plenty of black pepper.")
            .tapPrepIngredient("Salt")
            .assertPrepProgress("Mise en place · 6 of 6")
            .tapNext()
            .assertStepProgress("Step 1 of 4")
            .tapBack()
            .assertPrepIngredient("Salt")
    }

    @Test
    fun step_card_lists_the_ingredients_the_step_mentions() = runRootBlocTest { component ->
        openCookMode(component)
        cookMode()
            .selectLayout("Step by step")
            .skipPrep()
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
    fun reopening_cook_mode_resumes_at_the_saved_step() = runRootBlocTest { component ->
        openCookMode(component)
        cookMode()
            .selectLayout("Step by step")
            .skipPrep()
            .tapNext()
            .tapNext()
            .assertStepProgress("Step 3 of 4")
            .close()
            .awaitDismissed()

        recipeDetail().awaitDisplayed().tapCookMode()
        cookMode().awaitDisplayed().assertStepProgress("Step 3 of 4")
    }

    @Test
    fun finishing_from_the_done_screen_closes_cook_mode() = runRootBlocTest { component ->
        openCookMode(component)
        cookMode()
            .selectLayout("Step by step")
            .skipPrep()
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

    @Test
    fun step_by_step_is_not_offered_when_the_flag_is_off() = runRootBlocTest { component ->
        openCookMode(component, stepsEnabled = false)
        cookMode().assertLayoutNotOffered("Step by step")
    }

    private fun androidx.compose.ui.test.ComposeUiTest.openCookMode(
        component: TestApplicationComponent,
        stepsEnabled: Boolean = true,
    ) {
        component.testFeatureFlags.set(FeatureFlagRegistry.CookModeSteps, stepsEnabled)
        recipeList().clickRecipe(TestRecipes.fullyPopulated.title)
        recipeDetail().awaitDisplayed().tapCookMode()
        cookMode().awaitDisplayed()
    }
}
