@file:OptIn(ExperimentalTestApi::class)

package com.plusmobileapps.chefmate.recipe.core.robots

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.waitUntilExactlyOneExists
import com.plusmobileapps.chefmate.recipe.core.scan.ScanRecipeTestTags

/**
 * Robot for the multi-photo "Scan from photo" screen. The camera and photo picker are platform UI
 * that `ComposeUiTest` can't drive, so this covers what the screen renders before any capture.
 */
class ScanRecipeRobot(private val test: ComposeUiTest) {

    private val onScreen = hasAnyAncestor(hasTestTag(ScanRecipeTestTags.SCREEN))

    fun awaitDisplayed(): ScanRecipeRobot = apply {
        test.waitUntilExactlyOneExists(hasTestTag(ScanRecipeTestTags.SCREEN))
    }

    /** Asserts the empty state offers the photo picker (always available, unlike the camera). */
    fun assertEmptyStateShown(): ScanRecipeRobot = apply {
        test.waitUntilExactlyOneExists(hasTestTag(ScanRecipeTestTags.EMPTY_STATE) and onScreen)
        test.onNode(hasTestTag(ScanRecipeTestTags.CHOOSE_PHOTOS) and onScreen).assertIsDisplayed()
    }

    /** Asserts the extract button is absent until at least one photo has been added. */
    fun assertExtractHidden(): ScanRecipeRobot = apply {
        test.onNode(hasTestTag(ScanRecipeTestTags.EXTRACT) and onScreen).assertDoesNotExist()
    }
}

fun ComposeUiTest.scanRecipe(): ScanRecipeRobot = ScanRecipeRobot(this)
