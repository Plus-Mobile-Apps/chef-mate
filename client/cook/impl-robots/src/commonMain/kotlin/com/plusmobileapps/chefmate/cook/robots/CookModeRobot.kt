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
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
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

    /** Asserts mise en place's progress label, e.g. `Mise en place · 3 of 6`. */
    fun assertPrepProgress(text: String): CookModeRobot = apply {
        test.waitUntilExactlyOneExists(tagged(CookModeTestTags.PREP_PROGRESS) and hasText(text))
    }

    /** Asserts mise en place's current ingredient is [text] (as rendered, e.g. scaled). */
    fun assertPrepIngredient(text: String): CookModeRobot = apply {
        test.waitUntilExactlyOneExists(tagged(CookModeTestTags.PREP_INGREDIENT) and hasText(text))
    }

    /** Asserts the steps listed as using the current ingredient include one reading [stepText]. */
    fun assertPrepUsedIn(stepText: String): CookModeRobot = apply {
        test
            .onNode(hasText(stepText) and hasAnyAncestor(hasTestTag(CookModeTestTags.PREP_USED_IN)))
            .performScrollTo()
            .assertIsDisplayed()
    }

    /** Mise en place: taps the ingredient [text] in the list, making it the current one. */
    fun tapPrepIngredient(text: String): CookModeRobot = apply {
        // The list is lazy: on a short screen the row isn't composed until the list scrolls to it.
        test.onNode(tagged(CookModeTestTags.PREP_LIST)).performScrollToNode(hasText(text))
        test
            .onNode(hasText(text) and hasAnyAncestor(hasTestTag(CookModeTestTags.PREP_LIST)))
            .performClick()
    }

    /** Mise en place: skips straight to the first step. */
    fun skipPrep(): CookModeRobot = apply {
        test.onNode(tagged(CookModeTestTags.PREP_SKIP)).performClick()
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

    // The timers menu and edit dialog are popups, so they aren't under the screen's node.
    private fun runningTimer(label: String) =
        hasTestTag(CookModeTestTags.RUNNING_TIMER) and hasText(label, substring = true)

    /** Opens the floating timers button's menu, unless it's already open. */
    fun openTimers(): CookModeRobot = apply {
        if (
            test
                .onAllNodes(hasTestTag(CookModeTestTags.TIMERS_MENU))
                .fetchSemanticsNodes()
                .isEmpty()
        ) {
            test.waitUntilExactlyOneExists(tagged(CookModeTestTags.TIMERS_BUTTON))
            test.onNode(tagged(CookModeTestTags.TIMERS_BUTTON)).performClick()
            test.waitUntilExactlyOneExists(hasTestTag(CookModeTestTags.TIMERS_MENU))
        }
    }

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

    /** Asserts a timer labelled [label] (e.g. "Step 1") is in the timers menu, opening it. */
    fun assertRunningTimerShown(label: String): CookModeRobot = apply {
        openTimers()
        test.waitUntilExactlyOneExists(runningTimer(label))
    }

    /** Taps the timer labelled [label] in the menu: pauses, resumes, or clears it when done. */
    fun tapRunningTimer(label: String): CookModeRobot = apply {
        openTimers()
        test.onNode(runningTimer(label)).performClick()
    }

    /** Gives the timer labelled [label] a new time left through its edit dialog. */
    fun editRunningTimer(label: String, minutes: Int, seconds: Int): CookModeRobot = apply {
        openTimers()
        test
            .onNode(
                hasTestTag(CookModeTestTags.RUNNING_TIMER_EDIT) and
                    hasAnyAncestor(runningTimer(label)),
            )
            .performClick()
        test.waitUntilExactlyOneExists(hasTestTag(CookModeTestTags.TIMER_EDIT_DIALOG))
        replaceText(CookModeTestTags.TIMER_EDIT_MINUTES, minutes.toString())
        replaceText(CookModeTestTags.TIMER_EDIT_SECONDS, seconds.toString())
        test.onNode(hasTestTag(CookModeTestTags.TIMER_EDIT_SAVE)).performClick()
        test.waitUntilDoesNotExist(hasTestTag(CookModeTestTags.TIMER_EDIT_DIALOG))
    }

    private fun replaceText(fieldTag: String, text: String) {
        test
            .onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(fieldTag)))
            .performTextReplacement(text)
    }

    /** Asserts the timer labelled [label] shows [countdown], e.g. `3:30`, opening the menu. */
    fun assertRunningTimerCountdown(label: String, countdown: String): CookModeRobot = apply {
        openTimers()
        test.waitUntilExactlyOneExists(runningTimer(label) and hasText(countdown, substring = true))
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
        openTimers()
        test
            .onNode(
                hasTestTag(CookModeTestTags.RUNNING_TIMER_DISMISS) and
                    hasAnyAncestor(runningTimer(label)),
            )
            .performClick()
    }

    /** Asserts there are no timers: the floating button is gone along with its menu. */
    fun assertNoRunningTimers(): CookModeRobot = apply {
        test.waitUntilDoesNotExist(hasTestTag(CookModeTestTags.RUNNING_TIMER))
        test.waitUntilDoesNotExist(tagged(CookModeTestTags.TIMERS_BUTTON))
    }
}

@OptIn(ExperimentalTestApi::class) fun ComposeUiTest.cookMode(): CookModeRobot = CookModeRobot(this)
