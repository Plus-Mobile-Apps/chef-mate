@file:OptIn(ExperimentalTestApi::class)

package com.plusmobileapps.chefmate.releasenotes.robots

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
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

    /** Scrolls [version]'s section into view (loading further pages as needed) and waits for it. */
    fun scrollToRelease(version: String): ReleaseNotesRobot = apply {
        val list = hasTestTag(ReleaseNotesTestTags.LIST) and onScreen
        test.waitUntilExactlyOneExists(list)
        test.waitUntil(timeoutMillis = 5_000) {
            runCatching { test.onNode(list).performScrollToKey(version) }.isSuccess
        }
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
