package com.plusmobileapps.chefmate.releasenotes.impl.ui

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.plusmobileapps.chefmate.releasenotes.ReleaseNoteItem
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotes
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotesBloc
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotesBloc.Model
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotesBloc.Status
import com.plusmobileapps.chefmate.releasenotes.ui.WhatsNewContent
import com.plusmobileapps.chefmate.ui.theme.ChefMateTheme
import kotlinx.coroutines.flow.MutableStateFlow

val previewReleaseNotes: ReleaseNotes =
    ReleaseNotes(
        version = "1.11.0",
        items =
            listOf(
                ReleaseNoteItem(
                    title = "Recipe search",
                    body =
                        "Find any recipe by name, ingredient, or tag from the new search screen.",
                ),
                ReleaseNoteItem(
                    title = "Quick filters",
                    body = "Narrow your recipes to favorites or recent cooks with a single tap.",
                ),
                ReleaseNoteItem(
                    title = "Cook mode in landscape",
                    body =
                        "Steps no longer slip behind the navigation bar when you turn your phone.",
                ),
                ReleaseNoteItem(title = "Bug fixes and polish"),
            ),
    )

private val previewHistory: List<ReleaseNotes> =
    listOf(
        previewReleaseNotes,
        ReleaseNotes(
            version = "1.10.0",
            items =
                listOf(
                    ReleaseNoteItem(
                        title = "Family grocery lists",
                        body = "Share a grocery list with everyone in your family.",
                    ),
                    ReleaseNoteItem(title = "Faster sync"),
                ),
        ),
        ReleaseNotes(
            version = "1.9.0",
            items =
                listOf(
                    ReleaseNoteItem(
                        title = "Meal plans",
                        body = "Plan the week and add every ingredient to your list at once.",
                    ),
                ),
        ),
    )

private fun releaseNotesBloc(model: Model): ReleaseNotesBloc =
    object : ReleaseNotesBloc {
        override val state = MutableStateFlow(model)

        override fun onBack() = Unit

        override fun onLoadMore() = Unit

        override fun onRetry() = Unit
    }

val previewReleaseNotesBloc: ReleaseNotesBloc =
    releaseNotesBloc(Model(releases = previewHistory, status = Status.Idle))

val previewReleaseNotesLoadingMoreBloc: ReleaseNotesBloc =
    releaseNotesBloc(Model(releases = previewHistory, status = Status.Loading, hasMore = true))

val previewReleaseNotesLoadMoreErrorBloc: ReleaseNotesBloc =
    releaseNotesBloc(Model(releases = previewHistory, status = Status.Error, hasMore = true))

val previewReleaseNotesEmptyBloc: ReleaseNotesBloc = releaseNotesBloc(Model(status = Status.Idle))

val previewReleaseNotesErrorBloc: ReleaseNotesBloc = releaseNotesBloc(Model(status = Status.Error))

/** The What's New sheet's body on a sheet-colored surface (the modal itself doesn't snapshot). */
@Composable
fun WhatsNewSheetPreviewContent() {
    Surface(color = ChefMateTheme.colorScheme.surfaceContainerLow) {
        WhatsNewContent(notes = previewReleaseNotes, onDoneClick = {})
    }
}

@Preview
@Composable
internal fun ReleaseNotesPreview() {
    ChefMateTheme { previewReleaseNotesBloc.Content(Modifier) }
}

@Preview
@Composable
internal fun ReleaseNotesEmptyPreview() {
    ChefMateTheme { previewReleaseNotesEmptyBloc.Content(Modifier) }
}

@Preview
@Composable
internal fun WhatsNewSheetPreview() {
    ChefMateTheme { WhatsNewSheetPreviewContent() }
}
