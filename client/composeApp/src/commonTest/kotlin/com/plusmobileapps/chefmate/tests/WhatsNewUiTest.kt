package com.plusmobileapps.chefmate.tests

import androidx.compose.ui.test.ExperimentalTestApi
import com.plusmobileapps.chefmate.buildconfig.BuildConfig
import com.plusmobileapps.chefmate.harness.runRootBlocTest
import com.plusmobileapps.chefmate.recipe.bottomnav.robots.bottomNav
import com.plusmobileapps.chefmate.releasenotes.ReleaseNoteItem
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotes
import com.plusmobileapps.chefmate.releasenotes.robots.releaseNotes
import com.plusmobileapps.chefmate.releasenotes.robots.whatsNewSheet
import com.plusmobileapps.chefmate.settings.robots.more
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class WhatsNewUiTest {

    private val currentRelease =
        ReleaseNotes(
            version = BuildConfig.VERSION_NAME,
            items = listOf(ReleaseNoteItem("Recipe search", "Find any recipe faster.")),
        )

    /** The current release, then 14 older ones — more than one page of history. */
    private val history =
        listOf(currentRelease) +
            (14 downTo 1).map { n ->
                ReleaseNotes("0.$n.0", listOf(ReleaseNoteItem("Older change $n")))
            }

    @Test
    fun new_release_with_notes_shows_the_sheet_on_launch_until_dismissed() =
        runRootBlocTest(beforeContent = { it.testReleaseNotesRepository.releases = history }) {
            whatsNewSheet().awaitDisplayed().assertItemShown("Recipe search").tapDone()

            whatsNewSheet().assertDismissed()
            bottomNav().clickMoreTab()
            more().awaitDisplayed()
        }

    @Test
    fun release_without_notes_shows_no_sheet() = runRootBlocTest {
        bottomNav().clickMoreTab()
        more().awaitDisplayed()

        whatsNewSheet().assertNotShown()
    }

    @Test
    fun more_tab_whats_new_lists_every_release_across_pages() =
        runRootBlocTest(beforeContent = { it.testReleaseNotesRepository.releases = history }) {
            whatsNewSheet().awaitDisplayed().tapDone().assertDismissed()
            bottomNav().clickMoreTab()
            more().awaitDisplayed().clickWhatsNewRow()

            releaseNotes()
                .awaitDisplayed()
                .assertItemShown("Recipe search")
                // Past the first page of 10, so this loads the second.
                .scrollToRelease("0.1.0")
                .assertItemShown("Older change 1")
        }

    @Test
    fun more_tab_whats_new_shows_empty_state_with_no_releases() = runRootBlocTest {
        bottomNav().clickMoreTab()
        more().awaitDisplayed().clickWhatsNewRow()

        releaseNotes().awaitDisplayed().assertEmpty()
    }
}
