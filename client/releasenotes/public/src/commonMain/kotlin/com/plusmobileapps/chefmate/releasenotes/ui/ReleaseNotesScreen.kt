package com.plusmobileapps.chefmate.releasenotes.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import chefmate.client.releasenotes.public.generated.resources.Res
import chefmate.client.releasenotes.public.generated.resources.release_notes_empty_message
import chefmate.client.releasenotes.public.generated.resources.release_notes_empty_title
import chefmate.client.releasenotes.public.generated.resources.release_notes_error
import chefmate.client.releasenotes.public.generated.resources.release_notes_retry
import chefmate.client.releasenotes.public.generated.resources.whats_new_title
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotes
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotesBloc
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotesBloc.Status
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotesTestTags
import com.plusmobileapps.chefmate.text.asTextData
import com.plusmobileapps.chefmate.ui.components.LocalPlusHeaderOverlap
import com.plusmobileapps.chefmate.ui.components.PlusButton
import com.plusmobileapps.chefmate.ui.components.PlusButtonVariant
import com.plusmobileapps.chefmate.ui.components.PlusHeaderContainer
import com.plusmobileapps.chefmate.ui.components.PlusHeaderData
import com.plusmobileapps.chefmate.ui.components.PlusLoadingIndicator
import com.plusmobileapps.chefmate.ui.theme.ChefMateTheme

/** How close to the end of the list (in items) the next page starts loading. */
private const val LoadMoreThreshold = 2

@Composable
fun ReleaseNotesScreen(bloc: ReleaseNotesBloc, modifier: Modifier = Modifier) {
    val state by bloc.state.collectAsState()

    PlusHeaderContainer(
        modifier = modifier.testTag(ReleaseNotesTestTags.SCREEN),
        data =
            PlusHeaderData.Child(
                title = Res.string.whats_new_title.asTextData(),
                onBackClick = bloc::onBack,
            ),
        scrollEnabled = false,
        drawContentBehindHeader = true,
    ) {
        when {
            state.releases.isNotEmpty() ->
                ReleaseList(
                    state = state,
                    onLoadMore = bloc::onLoadMore,
                    onRetry = bloc::onRetry,
                )
            state.status == Status.Loading -> CenteredLoading()
            state.status == Status.Error ->
                ErrorMessage(
                    onRetry = bloc::onRetry,
                    modifier = Modifier.padding(LocalPlusHeaderOverlap.current.contentPadding()),
                )
            else -> EmptyMessage()
        }
    }
}

@Composable
private fun ReleaseList(
    state: ReleaseNotesBloc.Model,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
) {
    val dimens = ChefMateTheme.dimens
    val listState = rememberLazyListState()
    val nearEnd by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= listState.layoutInfo.totalItemsCount - 1 - LoadMoreThreshold
        }
    }
    // Re-checked whenever a page lands, so a page too short to fill the screen pulls the next one.
    LaunchedEffect(listState, state.releases.size, state.hasMore) {
        snapshotFlow { nearEnd }.collect { if (it && state.hasMore) onLoadMore() }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().testTag(ReleaseNotesTestTags.LIST),
        contentPadding =
            LocalPlusHeaderOverlap.current.contentPadding(
                start = dimens.paddingNormal,
                end = dimens.paddingNormal,
                bottom = dimens.paddingLarge,
            ),
    ) {
        items(items = state.releases, key = { it.version }) { release ->
            ReleaseSection(
                release = release,
                isFirst = release === state.releases.first(),
                modifier = Modifier.testTag(ReleaseNotesTestTags.RELEASE_PREFIX + release.version),
            )
        }
        item(key = "footer") {
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = dimens.paddingNormal),
                contentAlignment = Alignment.Center,
            ) {
                when (state.status) {
                    Status.Loading -> PlusLoadingIndicator(modifier = Modifier.size(32.dp))
                    Status.Error -> ErrorMessage(onRetry = onRetry)
                    Status.Idle -> Unit
                }
            }
        }
    }
}

@Composable
private fun ReleaseSection(release: ReleaseNotes, isFirst: Boolean, modifier: Modifier = Modifier) {
    val dimens = ChefMateTheme.dimens
    Column(modifier = modifier.fillMaxWidth()) {
        if (!isFirst) HorizontalDivider()
        Text(
            text = releaseVersionLabel(release.version).localized(),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = dimens.paddingLarge, bottom = dimens.paddingNormal),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(dimens.paddingNormal),
            modifier = Modifier.padding(bottom = dimens.paddingLarge),
        ) {
            release.items.forEach { item -> ReleaseNoteItemRow(item = item) }
        }
    }
}

@Composable
private fun CenteredLoading() {
    Box(
        modifier = Modifier.fillMaxSize().padding(LocalPlusHeaderOverlap.current.contentPadding()),
        contentAlignment = Alignment.Center,
    ) {
        PlusLoadingIndicator(modifier = Modifier.size(48.dp))
    }
}

@Composable
private fun EmptyMessage() {
    val dimens = ChefMateTheme.dimens
    Column(
        modifier =
            Modifier.fillMaxSize()
                .padding(LocalPlusHeaderOverlap.current.contentPadding())
                .padding(dimens.paddingLarge)
                .testTag(ReleaseNotesTestTags.EMPTY),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = Res.string.release_notes_empty_title.asTextData().localized(),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            text = Res.string.release_notes_empty_message.asTextData().localized(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = dimens.paddingSmall),
        )
    }
}

@Composable
private fun ErrorMessage(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val dimens = ChefMateTheme.dimens
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(dimens.paddingLarge)
                .testTag(ReleaseNotesTestTags.ERROR),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(dimens.paddingNormal),
    ) {
        Text(
            text = Res.string.release_notes_error.asTextData().localized(),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        PlusButton(
            text = Res.string.release_notes_retry.asTextData(),
            variant = PlusButtonVariant.SECONDARY,
            modifier = Modifier.testTag(ReleaseNotesTestTags.RETRY_BUTTON),
            onClick = onRetry,
        )
    }
}
