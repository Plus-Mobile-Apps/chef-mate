package com.plusmobileapps.chefmate.ui.screenshot

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.plusmobileapps.chefmate.releasenotes.impl.ui.WhatsNewSheetPreviewContent
import com.plusmobileapps.chefmate.releasenotes.impl.ui.previewReleaseNotesBloc
import com.plusmobileapps.chefmate.releasenotes.impl.ui.previewReleaseNotesEmptyBloc
import com.plusmobileapps.chefmate.releasenotes.impl.ui.previewReleaseNotesErrorBloc
import com.plusmobileapps.chefmate.releasenotes.impl.ui.previewReleaseNotesLoadMoreErrorBloc
import com.plusmobileapps.chefmate.releasenotes.impl.ui.previewReleaseNotesLoadingMoreBloc
import com.plusmobileapps.chefmate.ui.Content
import com.plusmobileapps.chefmate.ui.theme.ChefMateTheme

@PreviewTest
@Preview(showBackground = true)
@Composable
fun WhatsNewSheetLightScreenshot() {
    ChefMateTheme { WhatsNewSheetPreviewContent() }
}

@PreviewTest
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun WhatsNewSheetDarkScreenshot() {
    ChefMateTheme(darkTheme = true) { WhatsNewSheetPreviewContent() }
}

@PreviewTest
@Preview(showBackground = true, heightDp = 800)
@Composable
fun ReleaseNotesLightScreenshot() {
    ChefMateTheme { previewReleaseNotesBloc.Content() }
}

@PreviewTest
@Preview(showBackground = true, heightDp = 800, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun ReleaseNotesDarkScreenshot() {
    ChefMateTheme(darkTheme = true) { previewReleaseNotesBloc.Content() }
}

@PreviewTest
@Preview(showBackground = true, heightDp = 1000)
@Composable
fun ReleaseNotesLoadingMoreScreenshot() {
    ChefMateTheme { previewReleaseNotesLoadingMoreBloc.Content() }
}

@PreviewTest
@Preview(showBackground = true, heightDp = 1000)
@Composable
fun ReleaseNotesLoadMoreErrorScreenshot() {
    ChefMateTheme { previewReleaseNotesLoadMoreErrorBloc.Content() }
}

@PreviewTest
@Preview(showBackground = true, heightDp = 800)
@Composable
fun ReleaseNotesEmptyScreenshot() {
    ChefMateTheme { previewReleaseNotesEmptyBloc.Content() }
}

@PreviewTest
@Preview(showBackground = true, heightDp = 800)
@Composable
fun ReleaseNotesErrorScreenshot() {
    ChefMateTheme { previewReleaseNotesErrorBloc.Content() }
}
