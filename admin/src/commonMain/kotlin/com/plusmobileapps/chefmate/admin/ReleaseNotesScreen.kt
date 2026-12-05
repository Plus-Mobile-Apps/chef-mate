@file:OptIn(ExperimentalTime::class)

package com.plusmobileapps.chefmate.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.launch

/**
 * Lists every `release_notes` row (drafts included) and edits them. Same list-detail shape as the
 * feature-flag [DashboardScreen]: editor beside the list on desktop, full screen otherwise.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReleaseNotesScreen(repo: ReleaseNotesAdminRepository, onSignOut: suspend () -> Unit) {
    val widthClass = LocalWidthClass.current
    val scope = rememberCoroutineScope()
    var releases by remember { mutableStateOf<List<AdminReleaseNotes>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<ReleaseNotesDraft?>(null) }
    var pendingDelete by remember { mutableStateOf<AdminReleaseNotes?>(null) }

    suspend fun reload() {
        loading = true
        error = null
        runCatching { repo.list() }
            .onSuccess { releases = it }
            .onFailure { error = it.message ?: "Failed to load release notes" }
        loading = false
    }

    LaunchedEffect(Unit) { reload() }

    // Today in UTC, which is what a bare date in `released_at` is stored as.
    val newDraft = { ReleaseNotesDraft.new(today = Clock.System.now().toString().take(10)) }

    fun save(draft: ReleaseNotesDraft, notes: AdminReleaseNotes) {
        scope.launch {
            val result =
                if (draft.isNew) runCatching { repo.create(notes) }
                else runCatching { repo.update(notes) }
            result
                .onSuccess {
                    reload()
                    // Re-open from the reloaded row on desktop so the editor shows what the
                    // database stored (e.g. the `now()` release time it filled in).
                    editing =
                        if (widthClass == WidthClass.Expanded) {
                            releases
                                .firstOrNull { it.version == notes.version }
                                ?.let(ReleaseNotesDraft::from)
                        } else null
                }
                .onFailure { error = it.message ?: "Save failed" }
        }
    }

    val listDetail = widthClass == WidthClass.Expanded

    if (!listDetail) {
        editing?.let { draft ->
            ReleaseNotesEditorScreen(
                draft = draft,
                error = error,
                onCancel = {
                    editing = null
                    error = null
                },
                onSave = { save(draft, it) },
            )
            return
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Release notes")
                        if (!widthClass.isCompact && !loading) {
                            Text(
                                "  ${releases.size}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(AdminDimens.paddingSmall),
                        modifier = Modifier.padding(end = AdminDimens.paddingSmall),
                    ) {
                        AdminIconButton(
                            Icons.Filled.Refresh,
                            "Refresh",
                            onClick = { scope.launch { reload() } },
                        )
                        AdminIconButton(
                            Icons.AutoMirrored.Filled.Logout,
                            "Sign out",
                            onClick = { scope.launch { onSignOut() } },
                        )
                        if (!widthClass.isCompact) {
                            AdminIconButton(
                                Icons.Filled.Add,
                                "New release",
                                onClick = { editing = newDraft() },
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            if (widthClass.isCompact) {
                AdminFloatingActionButton(
                    text = "New release",
                    icon = Icons.Filled.Add,
                    onClick = { editing = newDraft() },
                )
            }
        },
    ) { padding ->
        val list: @Composable (Modifier) -> Unit = { modifier ->
            ReleaseList(
                releases = releases,
                loading = loading,
                error = error,
                selectedVersion = editing?.takeIf { listDetail && !it.isNew }?.version,
                onEdit = { editing = ReleaseNotesDraft.from(it) },
                onDelete = { pendingDelete = it },
                bottomPadding =
                    if (widthClass.isCompact) AdminDimens.fabClearance
                    else AdminDimens.paddingLarge,
                modifier = modifier,
            )
        }

        if (listDetail) {
            Row(Modifier.fillMaxSize().padding(padding)) {
                list(Modifier.weight(0.42f).fillMaxHeight())
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Box(Modifier.weight(0.58f).fillMaxHeight()) {
                    val draft = editing
                    if (draft == null) {
                        EmptyReleaseDetail(onNew = { editing = newDraft() })
                    } else {
                        ReleaseNotesEditorPane(
                            draft = draft,
                            onCancel = { editing = null },
                            onSave = { save(draft, it) },
                        )
                    }
                }
            }
        } else {
            CenteredContent(maxWidth = 840.dp, modifier = Modifier.padding(padding)) {
                list(Modifier.fillMaxSize())
            }
        }
    }

    pendingDelete?.let { notes ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete notes for ${notes.version}?") },
            text = {
                Text(
                    "This permanently removes the row. Users on ${notes.version} who haven't " +
                        "opened the app yet won't see a What's new sheet, and it disappears from " +
                        "the in-app history. To hide it but keep it, unpublish it instead.",
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(AdminDimens.paddingNormal)) {
                    AdminButton(
                        text = "Cancel",
                        variant = AdminButtonVariant.SECONDARY,
                        onClick = { pendingDelete = null },
                    )
                    AdminButton(
                        text = "Delete",
                        variant = AdminButtonVariant.DESTRUCTIVE,
                        onClick = {
                            val version = notes.version
                            pendingDelete = null
                            if (editing?.version == version && editing?.isNew == false) {
                                editing = null
                            }
                            scope.launch {
                                runCatching { repo.delete(version) }
                                    .onSuccess { reload() }
                                    .onFailure { error = it.message ?: "Delete failed" }
                            }
                        },
                    )
                }
            },
        )
    }
}

@Composable
private fun ReleaseList(
    releases: List<AdminReleaseNotes>,
    loading: Boolean,
    error: String?,
    selectedVersion: String?,
    onEdit: (AdminReleaseNotes) -> Unit,
    onDelete: (AdminReleaseNotes) -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        error?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.error,
                modifier =
                    Modifier.padding(
                        horizontal = AdminDimens.paddingNormal,
                        vertical = AdminDimens.paddingExtraSmall,
                    ),
            )
        }
        when {
            loading ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    AdminLoadingIndicator()
                }
            releases.isEmpty() ->
                EmptyMessage("No release notes yet. Use “New release” to write the first one.")
            else ->
                LazyColumn(
                    contentPadding =
                        PaddingValues(
                            start = AdminDimens.paddingSmall,
                            end = AdminDimens.paddingSmall,
                            top = AdminDimens.paddingExtraSmall,
                            bottom = bottomPadding,
                        ),
                    verticalArrangement = Arrangement.spacedBy(AdminDimens.paddingExtraSmall),
                ) {
                    items(releases, key = { it.version }) { notes ->
                        ReleaseRow(
                            notes = notes,
                            selected = notes.version == selectedVersion,
                            onEdit = { onEdit(notes) },
                            onDelete = { onDelete(notes) },
                        )
                    }
                }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReleaseRow(
    notes: AdminReleaseNotes,
    selected: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .background(if (selected) colors.secondaryContainer else Color.Transparent)
                .clickable(onClick = onEdit)
                .padding(
                    start = AdminDimens.paddingNormal,
                    end = AdminDimens.paddingExtraSmall,
                    top = AdminDimens.paddingNormal,
                    bottom = AdminDimens.paddingNormal,
                ),
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(AdminDimens.paddingSmall),
        ) {
            Text(
                notes.version,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            notes.items.firstOrNull()?.let {
                Text(
                    it.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (notes.published) {
                    Pill("Published", colors.primary, colors.onPrimary)
                } else {
                    Pill("Draft", colors.surfaceContainerHighest, colors.onSurfaceVariant)
                }
                notes.releasedAt?.let { Pill(ReleaseNotesDraft.datePart(it)) }
                Pill(if (notes.items.size == 1) "1 item" else "${notes.items.size} items")
                notes.platforms
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { Pill(it.joinToString(", ", transform = FlagDraft::platformLabel)) }
            }
        }
        AdminPlainIconButton(
            icon = Icons.Outlined.Delete,
            label = "Delete",
            onClick = onDelete,
            tint = colors.error,
        )
    }
}

@Composable
private fun EmptyReleaseDetail(onNew: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(AdminDimens.paddingExtraLarge),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(72.dp)
                .clip(MaterialTheme.shapes.extraLarge)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.NewReleases,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(32.dp),
            )
        }
        Spacer(Modifier.size(AdminDimens.paddingNormal))
        Text("Select a release to edit it", style = MaterialTheme.typography.titleMedium)
        Text(
            "or write notes for a new version.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier =
                Modifier.padding(
                    top = AdminDimens.paddingExtraSmall,
                    bottom = AdminDimens.paddingNormal,
                ),
        )
        AdminButton(text = "New release", onClick = onNew)
    }
}
