@file:OptIn(ExperimentalMaterial3Api::class)

package com.plusmobileapps.chefmate.releasenotes.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import chefmate.client.releasenotes.public.generated.resources.Res
import chefmate.client.releasenotes.public.generated.resources.whats_new_done
import chefmate.client.releasenotes.public.generated.resources.whats_new_title
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotes
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotesTestTags
import com.plusmobileapps.chefmate.releasenotes.WhatsNewService
import com.plusmobileapps.chefmate.text.asTextData
import com.plusmobileapps.chefmate.ui.components.PlusButton
import com.plusmobileapps.chefmate.ui.components.PlusResponsiveModal
import com.plusmobileapps.chefmate.ui.theme.ChefMateTheme

/**
 * Shows the What's New sheet whenever [service] has notes pending. Wired once at the app root, next
 * to the toast and review hosts, so it appears over whichever screen the app launched into.
 */
@Composable
fun WhatsNewHost(service: WhatsNewService) {
    val notes by service.pending.collectAsState()
    notes?.let { WhatsNewSheet(notes = it, onDismiss = service::onDismissed) }
}

/**
 * A bottom sheet (a centered dialog on wide windows) titled "What's new" over a scrollable list of
 * the release's highlights. Dragging it down, tapping outside, or "Got it" all dismiss it.
 */
@Composable
fun WhatsNewSheet(notes: ReleaseNotes, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    PlusResponsiveModal(
        onDismissRequest = onDismiss,
        // Opens half-way for a long list; drag up to read the rest, or down to dismiss.
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false),
        modifier = modifier.testTag(ReleaseNotesTestTags.WHATS_NEW_SHEET),
    ) {
        WhatsNewContent(notes = notes, onDoneClick = onDismiss)
    }
}

/** The sheet's body, outside the modal so previews and screenshot tests can render it. */
@Composable
fun WhatsNewContent(notes: ReleaseNotes, onDoneClick: () -> Unit, modifier: Modifier = Modifier) {
    val dimens = ChefMateTheme.dimens
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = dimens.paddingLarge)
                .navigationBarsPadding(),
    ) {
        Text(
            text = Res.string.whats_new_title.asTextData().localized(),
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = releaseVersionLabel(notes.version).localized(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = dimens.paddingExtraSmall),
        )
        Column(
            modifier =
                Modifier.weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = dimens.paddingLarge),
            verticalArrangement = Arrangement.spacedBy(dimens.paddingLarge),
        ) {
            notes.items.forEach { item -> ReleaseNoteItemRow(item = item) }
        }
        PlusButton(
            text = Res.string.whats_new_done.asTextData(),
            modifier =
                Modifier.fillMaxWidth()
                    .padding(bottom = dimens.paddingNormal)
                    .testTag(ReleaseNotesTestTags.WHATS_NEW_DONE),
            onClick = onDoneClick,
        )
    }
}
