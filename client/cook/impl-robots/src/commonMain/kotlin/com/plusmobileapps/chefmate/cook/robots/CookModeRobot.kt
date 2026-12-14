package com.plusmobileapps.chefmate.cook.robots

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.waitUntilDoesNotExist
import androidx.compose.ui.test.waitUntilExactlyOneExists
import com.plusmobileapps.chefmate.cook.ui.CookModeTestTags

/**
 * Robot for Cook Mode. Lookups are scoped to the Cook Mode screen so text on the screen behind it
 * (recipe detail) never satisfies a matcher.
 *
 * Construct via [cookMode] from inside a `runComposeUiTest { … }` block.
 */
@OptIn(ExperimentalTestApi::class)
class CookModeRobot(private val test: ComposeUiTest) {

    private val onScreen = hasAnyAncestor(hasTestTag(CookModeTestTags.SCREEN))

    private fun runningTimer(label: String) =
        hasTestTag(CookModeTestTags.RUNNING_TIMER) and hasText(label, substring = true) and onScreen

    fun awaitDisplayed(): CookModeRobot = apply {
        test.waitUntilExactlyOneExists(hasTestTag(CookModeTestTags.SCREEN))
    }

    /**
     * Taps the timer chip for [duration] (as written in the step, e.g. "45 minutes"). On a phone in
     * the split layout the directions are on their own page, so this switches to it first.
     */
    fun tapStepTimer(duration: String): CookModeRobot = apply {
        val directionsTab =
            SemanticsMatcher.keyIsDefined(SemanticsProperties.Role) and
                hasText("Directions") and
                onScreen
        test
            .onAllNodes(directionsTab)
            .fetchSemanticsNodes()
            .takeIf { it.isNotEmpty() }
            ?.let {
                test.onNode(directionsTab).performClick()
            }
        val chip = hasTestTag(CookModeTestTags.STEP_TIMER) and hasText(duration) and onScreen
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
        test.waitUntilDoesNotExist(hasTestTag(CookModeTestTags.RUNNING_TIMER) and onScreen)
    }
}

@OptIn(ExperimentalTestApi::class) fun ComposeUiTest.cookMode(): CookModeRobot = CookModeRobot(this)
