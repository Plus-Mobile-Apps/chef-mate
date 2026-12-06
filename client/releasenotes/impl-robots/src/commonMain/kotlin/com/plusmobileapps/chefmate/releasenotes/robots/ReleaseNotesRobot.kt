@file:OptIn(ExperimentalTestApi::class)

package com.plusmobileapps.chefmate.releasenotes.robots

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.waitUntilDoesNotExist
import androidx.compose.ui.test.waitUntilExactlyOneExists
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotesTestTags

/**
 * Robot for Settings → What's new (the release-notes history). Lookups are scoped to a descendant
 * of [ReleaseNotesTestTags.SCREEN].
 */
class ReleaseNotesRobot(private val test: ComposeUiTest) {

    private val onScreen = hasAnyAncestor(hasTestTag(ReleaseNotesTestTags.SCREEN))

    fun awaitDisplayed(): ReleaseNotesRobot = apply {
        test.waitUntilExactlyOneExists(hasTestTag(ReleaseNotesTestTags.SCREEN))
    }

    /**
     * Scrolls [version]'s section into view and waits for it. Later pages only load once the list
     * is scrolled near its end, so while [version] isn't loaded yet this swipes up like a user
     * would. Without that, a screen too short to show the whole first page never requests the next
     * one.
     */
    fun scrollToRelease(version: String): ReleaseNotesRobot = apply {
        val list = hasTestTag(ReleaseNotesTestTags.LIST) and onScreen
        test.waitUntilExactlyOneExists(list)
        val found =
            (1..MAX_SWIPES).any {
                test.waitForIdle()
                val scrolled = runCatching {
                    test.onNode(list).performScrollToKey(version)
                }
                    .isSuccess
                if (!scrolled) test.onNode(list).performTouchInput { swipeUp() }
                scrolled
            }
        check(found) { "Release $version never appeared after $MAX_SWIPES swipes" }
        test.waitUntilExactlyOneExists(
            hasTestTag(ReleaseNotesTestTags.RELEASE_PREFIX + version) and onScreen,
        )
    }

    fun assertItemShown(title: String): ReleaseNotesRobot = apply {
        test.waitUntilExactlyOneExists(hasText(title) and onScreen)
    }

    fun assertEmpty(): ReleaseNotesRobot = apply {
        test.waitUntilExactlyOneExists(hasTestTag(ReleaseNotesTestTags.EMPTY) and onScreen)
    }
}

private const val MAX_SWIPES = 30

fun ComposeUiTest.releaseNotes(): ReleaseNotesRobot = ReleaseNotesRobot(this)

/** Robot for the What's New sheet shown on a release's first launch. */
class WhatsNewSheetRobot(private val test: ComposeUiTest) {

    private val onSheet = hasAnyAncestor(hasTestTag(ReleaseNotesTestTags.WHATS_NEW_SHEET))

    fun awaitDisplayed(): WhatsNewSheetRobot = apply {
        test.waitUntilExactlyOneExists(hasTestTag(ReleaseNotesTestTags.WHATS_NEW_DONE) and onSheet)
    }

    fun assertItemShown(title: String): WhatsNewSheetRobot = apply {
        test.waitUntilExactlyOneExists(hasText(title) and onSheet)
    }

    fun tapDone(): WhatsNewSheetRobot = apply {
        test.onNode(hasTestTag(ReleaseNotesTestTags.WHATS_NEW_DONE) and onSheet).performClick()
    }

    fun assertDismissed(): WhatsNewSheetRobot = apply {
        test.waitUntilDoesNotExist(hasTestTag(ReleaseNotesTestTags.WHATS_NEW_DONE))
    }

    fun assertNotShown(): WhatsNewSheetRobot = apply {
        test.waitForIdle()
        test.onNode(hasTestTag(ReleaseNotesTestTags.WHATS_NEW_DONE)).assertDoesNotExist()
    }
}

fun ComposeUiTest.whatsNewSheet(): WhatsNewSheetRobot = WhatsNewSheetRobot(this)
