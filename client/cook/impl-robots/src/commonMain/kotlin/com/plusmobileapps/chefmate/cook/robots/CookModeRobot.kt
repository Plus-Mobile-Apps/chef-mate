package com.plusmobileapps.chefmate.cook.robots

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.waitUntilDoesNotExist
import androidx.compose.ui.test.waitUntilExactlyOneExists
import com.plusmobileapps.chefmate.cook.ui.CookModeTestTags

/**
 * Robot for cook mode, including the step-by-step guided walkthrough and its Done screen.
 *
 * Construct via [cookMode] from inside a `runComposeUiTest { … }` block.
 */
@OptIn(ExperimentalTestApi::class)
class CookModeRobot(private val test: ComposeUiTest) {

    private val onScreen = hasTestTag(CookModeTestTags.SCREEN)

    private fun tagged(tag: String) = hasTestTag(tag) and hasAnyAncestor(onScreen)

    fun awaitDisplayed(): CookModeRobot = apply { test.waitUntilExactlyOneExists(onScreen) }

    fun awaitDismissed(): CookModeRobot = apply { test.waitUntilDoesNotExist(onScreen) }

    /** Picks a layout by its menu label, e.g. `Step by step`. */
    fun selectLayout(label: String): CookModeRobot = apply {
        test.onNode(tagged(CookModeTestTags.LAYOUT_MENU)).performClick()
        test.onNode(hasText(label)).performClick()
    }

    /** Opens the layout menu and asserts it has no [label] option. Leaves the menu open. */
    fun assertLayoutNotOffered(label: String): CookModeRobot = apply {
        test.onNode(tagged(CookModeTestTags.LAYOUT_MENU)).performClick()
        test.onNode(hasText(label)).assertDoesNotExist()
    }

    /** Asserts the walkthrough's progress label, e.g. `Step 3 of 4`. */
    fun assertStepProgress(text: String): CookModeRobot = apply {
        test.waitUntilExactlyOneExists(tagged(CookModeTestTags.STEP_PROGRESS) and hasText(text))
        test.onNode(tagged(CookModeTestTags.STEP_PROGRESS)).assertTextEquals(text)
    }

    /** Asserts the current step card lists the ingredient [text] (as rendered, e.g. scaled). */
    fun assertStepIngredient(text: String): CookModeRobot = apply {
        test
            .onNode(hasText(text) and hasAnyAncestor(hasTestTag(CookModeTestTags.STEP_INGREDIENTS)))
            .performScrollTo()
            .assertIsDisplayed()
    }

    /** Taps the ingredient [text] on the step card, striking it out (or back in). */
    fun tapStepIngredient(text: String): CookModeRobot = apply {
        test
            .onNode(hasText(text) and hasAnyAncestor(hasTestTag(CookModeTestTags.STEP_INGREDIENTS)))
            .performScrollTo()
            .performClick()
    }

    fun tapNext(): CookModeRobot = apply {
        test.onNode(tagged(CookModeTestTags.STEP_NEXT)).performClick()
    }

    fun tapBack(): CookModeRobot = apply {
        test.onNode(tagged(CookModeTestTags.STEP_BACK)).performClick()
    }

    fun awaitDoneScreen(): CookModeRobot = apply {
        test.waitUntilExactlyOneExists(tagged(CookModeTestTags.DONE))
    }

    /** Done screen: taps the star giving [stars] stars. */
    fun rate(stars: Int): CookModeRobot = apply {
        test
            .onNode(hasContentDescription("$stars stars") and hasAnyAncestor(onScreen))
            .performClick()
    }

    /** Done screen: finishes the active recipe. */
    fun tapFinish(): CookModeRobot = apply {
        test.onNode(tagged(CookModeTestTags.DONE_FINISH)).performScrollTo().performClick()
    }

    /** Closes cook mode without finishing, keeping the recipe's progress. */
    fun close(): CookModeRobot = apply {
        test.onNode(hasContentDescription("Close") and hasAnyAncestor(onScreen)).performClick()
    }

    private fun runningTimer(label: String) =
        tagged(CookModeTestTags.RUNNING_TIMER) and hasText(label, substring = true)

    /**
     * Taps the timer chip for [duration] (as written in the step, e.g. "45 minutes"). On a phone in
     * the split layout the directions are on their own page, so this switches to it first.
     */
    fun tapStepTimer(duration: String): CookModeRobot = apply {
        val directionsTab =
            SemanticsMatcher.keyIsDefined(SemanticsProperties.Role) and
                hasText("Directions") and
                hasAnyAncestor(onScreen)
        if (test.onAllNodes(directionsTab).fetchSemanticsNodes().isNotEmpty()) {
            test.onNode(directionsTab).performClick()
        }
        val chip = tagged(CookModeTestTags.STEP_TIMER) and hasText(duration)
        test.waitUntilExactlyOneExists(chip)
        test.onNode(chip).performClick()
    }

    /** Asserts a running timer labelled [label] (e.g. "Step 1") shows in the timers bar. */
    fun assertRunningTimerShown(label: String): CookModeRobot = apply {
        test.waitUntilExactlyOneExists(runningTimer(label))
    }

    /** Taps the running timer labelled [label]: pauses, resumes, or clears it when done. */
    fun tapRunningTimer(label: String): CookModeRobot = apply {
        test.onNode(runningTimer(label)).performClick()
    }

    /** Asserts the running timer labelled [label] is paused. */
    fun assertRunningTimerPaused(label: String): CookModeRobot = apply {
        test.waitUntilExactlyOneExists(
            runningTimer(label) and
                SemanticsMatcher("is paused") { node ->
                    node.config
                        .getOrNull(SemanticsProperties.StateDescription)
                        ?.startsWith("Paused") == true
                },
        )
    }

    /** Dismisses the running timer labelled [label] with its ✕. */
    fun dismissRunningTimer(label: String): CookModeRobot = apply {
        test
            .onNode(
                hasTestTag(CookModeTestTags.RUNNING_TIMER_DISMISS) and
                    hasAnyAncestor(runningTimer(label)),
            )
            .performClick()
    }

    fun assertNoRunningTimers(): CookModeRobot = apply {
        test.waitUntilDoesNotExist(tagged(CookModeTestTags.RUNNING_TIMER))
    }
}

@OptIn(ExperimentalTestApi::class) fun ComposeUiTest.cookMode(): CookModeRobot = CookModeRobot(this)
