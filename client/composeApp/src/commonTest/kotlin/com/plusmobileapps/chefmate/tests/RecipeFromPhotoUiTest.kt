@file:OptIn(ExperimentalTestApi::class)

package com.plusmobileapps.chefmate.tests

import androidx.compose.ui.test.ExperimentalTestApi
import com.plusmobileapps.chefmate.aichat.robots.aiChat
import com.plusmobileapps.chefmate.featureflag.FeatureFlagRegistry
import com.plusmobileapps.chefmate.harness.runRootBlocTest
import com.plusmobileapps.chefmate.recipe.bottomnav.robots.bottomNav
import com.plusmobileapps.chefmate.recipe.core.robots.editRecipe
import com.plusmobileapps.chefmate.recipe.core.robots.scanRecipe
import com.plusmobileapps.chefmate.recipe.list.robots.recipeList
import com.plusmobileapps.chefmate.settings.robots.more
import kotlin.test.Test

/**
 * Covers the two entry points for "create a recipe from a photo": the recipe-list add-recipe
 * chooser (which opens the multi-photo scan screen) and the AI-chat attach-photo button. The
 * platform camera and image picker can't be driven inside `ComposeUiTest`, so these flows assert
 * the affordances are wired up; the extraction → editor navigation itself is covered by unit tests
 * on the BLoCs.
 */
@OptIn(ExperimentalTestApi::class)
class RecipeFromPhotoUiTest {

    @Test
    fun add_menu_offers_scan_from_photo_and_create_opens_editor() =
        runRootBlocTest(
            // Seed the flag before the list composes so the add button is in chooser mode on the
            // first frame; flipping it inside the block would race the initial composition.
            beforeContent = {
                it.testFeatureFlags.set(FeatureFlagRegistry.ScanRecipeFromPhoto, true)
            },
        ) {
            recipeList().openAddMenu().assertScanFromPhotoShown().tapCreateRecipe()

            editRecipe().awaitDisplayed()
        }

    @Test
    fun scan_from_photo_opens_scan_screen() =
        runRootBlocTest(
            beforeContent = {
                it.testFeatureFlags.set(FeatureFlagRegistry.ScanRecipeFromPhoto, true)
                // Scanning is premium-only.
                it.testSubscriptionRepository.setSubscribed(true)
            },
        ) {
            recipeList().openAddMenu().tapScanFromPhoto()

            scanRecipe().awaitDisplayed().assertEmptyStateShown().assertExtractHidden()
        }

    @Test
    fun scan_from_photo_is_locked_without_premium_and_opens_upsell() =
        runRootBlocTest(
            beforeContent = {
                it.testFeatureFlags.set(FeatureFlagRegistry.ScanRecipeFromPhoto, true)
                // Not subscribed is the default; stated here because it's what's under test.
                it.testSubscriptionRepository.setSubscribed(false)
            },
        ) {
            recipeList()
                .openAddMenu()
                .assertScanFromPhotoLocked()
                .tapScanFromPhoto()
                .assertPremiumRequiredShown()
        }

    @Test
    fun add_button_opens_editor_directly_when_scan_flag_disabled() = runRootBlocTest {
        // Flag defaults to off: adding a recipe must open the blank editor with no chooser.
        recipeList().tapAddRecipe()

        editRecipe().awaitDisplayed()
    }

    @Test
    fun ai_chat_shows_attach_photo_button() = runRootBlocTest { component ->
        component.testFeatureFlags.set(FeatureFlagRegistry.AiChat, true)
        component.testSubscriptionRepository.setSubscribed(true)

        bottomNav().clickMoreTab()
        more().awaitDisplayed().clickAiChatRow()

        aiChat().assertAttachPhotoShown()
    }
}
