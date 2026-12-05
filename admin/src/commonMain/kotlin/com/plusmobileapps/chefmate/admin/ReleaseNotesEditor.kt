package com.plusmobileapps.chefmate.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Full-screen editor for phone and tablet widths, laid out like [FlagEditorScreen]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReleaseNotesEditorScreen(
    draft: ReleaseNotesDraft,
    error: String?,
    onCancel: () -> Unit,
    onSave: (AdminReleaseNotes) -> Unit,
) {
    var state by remember(draft) { mutableStateOf(draft) }
    val validation = ReleaseNotesDraftValidator.validate(state)
    val save = { if (validation.isValid) onSave(state.toNotes()) }

    Scaffold(
        modifier = Modifier.editorShortcuts(dirty = state != draft, onSave = save, onCancel),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                title = { Text(if (draft.isNew) "New release" else "Edit ${draft.version}") },
                navigationIcon = {
                    AdminIconButton(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        "Back",
                        onClick = onCancel,
                        modifier = Modifier.padding(start = AdminDimens.paddingSmall),
                    )
                },
            )
        },
        floatingActionButton = {
            AdminFloatingActionButton(
                text = if (draft.isNew) "Create" else "Save",
                icon = Icons.Filled.Check,
                onClick = save,
            )
        },
    ) { padding ->
        CenteredContent(
            maxWidth = 760.dp,
            modifier = Modifier.padding(padding).verticalScroll(rememberScrollState()),
        ) {
            Column(
                Modifier.padding(
                    start = AdminDimens.paddingNormal,
                    end = AdminDimens.paddingNormal,
                    top = AdminDimens.paddingNormal,
                    bottom = AdminDimens.fabClearance,
                ),
                verticalArrangement = Arrangement.spacedBy(AdminDimens.paddingNormal),
            ) {
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                ReleaseNotesForm(state, validation, onChange = { state = it })
            }
        }
    }
}

/** Embedded editor for the desktop detail pane, as [FlagEditorPane]. */
@Composable
fun ReleaseNotesEditorPane(
    draft: ReleaseNotesDraft,
    onCancel: () -> Unit,
    onSave: (AdminReleaseNotes) -> Unit,
) {
    var state by remember(draft) { mutableStateOf(draft) }
    val validation = ReleaseNotesDraftValidator.validate(state)
    val dirty = state != draft
    val save = { if (validation.isValid) onSave(state.toNotes()) }

    Column(Modifier.fillMaxSize().editorShortcuts(dirty = dirty, onSave = save, onCancel)) {
        Row(
            Modifier.fillMaxWidth()
                .padding(
                    start = AdminDimens.paddingNormal,
                    end = AdminDimens.paddingLarge,
                    top = AdminDimens.paddingSmall,
                    bottom = AdminDimens.paddingSmall,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AdminIconButton(Icons.Filled.Close, if (dirty) "Discard" else "Close", onCancel)
            Spacer(Modifier.width(AdminDimens.paddingNormal))
            Column(Modifier.weight(1f)) {
                Text(
                    if (draft.isNew) "New release" else draft.version,
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = if (draft.isNew) null else FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (dirty) "Unsaved changes · Ctrl/⌘ S to save" else "No changes",
                    style = MaterialTheme.typography.bodySmall,
                    color =
                        if (dirty) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AdminButton(
                text = if (draft.isNew) "Create release" else "Save",
                onClick = save,
                enabled = validation.isValid && dirty,
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        CenteredContent(
            maxWidth = 760.dp,
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
        ) {
            Column(Modifier.padding(AdminDimens.paddingLarge)) {
                ReleaseNotesForm(state, validation, onChange = { state = it })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReleaseNotesForm(
    state: ReleaseNotesDraft,
    validation: ReleaseNotesValidation,
    onChange: (ReleaseNotesDraft) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(AdminDimens.paddingLarge)) {
        OutlinedTextField(
            value = state.version,
            onValueChange = { onChange(state.copy(version = it)) },
            label = { Text("Version") },
            singleLine = true,
            shape = PillShape,
            // Version is the primary key, so it's fixed once the row exists.
            enabled = state.isNew,
            isError = validation.versionError != null,
            supportingText = {
                Text(
                    validation.versionError
                        ?: "Must match the app's version name exactly, e.g. 1.10.6",
                )
            },
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth(),
        )

        AdminOutlinedSection("Publishing") {
            Column {
                LabeledSwitch(
                    checked = state.published,
                    label = if (state.published) "Published" else "Draft",
                    onCheckedChange = { onChange(state.copy(published = it)) },
                )
                Text(
                    if (state.published) {
                        "Users on this version see the What's new sheet once, and it's listed " +
                            "in Settings → What's new."
                    } else {
                        "Hidden from the app until published."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = AdminDimens.paddingExtraSmall),
                )
            }
            OutlinedTextField(
                value = state.releaseDate,
                onValueChange = { onChange(state.copy(releaseDate = it)) },
                label = { Text("Release date") },
                placeholder = { Text("YYYY-MM-DD") },
                singleLine = true,
                shape = PillShape,
                isError = validation.releaseDateError != null,
                supportingText = {
                    Text(
                        validation.releaseDateError
                            ?: "Orders the in-app history, newest first. Blank = now.",
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Column(verticalArrangement = Arrangement.spacedBy(AdminDimens.paddingSmall)) {
                SectionLabel("Platforms (none = all)")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(AdminDimens.paddingSmall)) {
                    FlagDraft.ALL_PLATFORMS.forEach { platform ->
                        val selected = platform in state.platforms
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onChange(
                                    state.copy(
                                        platforms =
                                            if (selected) state.platforms - platform
                                            else state.platforms + platform,
                                    ),
                                )
                            },
                            label = { Text(FlagDraft.platformLabel(platform)) },
                        )
                    }
                }
            }
        }

        AdminOutlinedSection("Items") {
            Text(
                "Shown in this order. Each needs a title; the description is optional.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.items.forEachIndexed { index, item ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ReleaseItemEditor(
                    index = index,
                    item = item,
                    isFirst = index == 0,
                    isLast = index == state.items.lastIndex,
                    titleError = validation.itemTitleErrors[item.id],
                    onChange = { updated -> onChange(state.updateItem(item.id) { updated }) },
                    onMove = { offset -> onChange(state.moveItem(item.id, offset)) },
                    onRemove = { onChange(state.removeItem(item.id)) },
                )
            }
            validation.itemsError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            AdminButton(
                text = "Add item",
                variant = AdminButtonVariant.SECONDARY,
                onClick = { onChange(state.addItem()) },
            )
        }
        Spacer(Modifier.height(AdminDimens.paddingSmall))
    }
}

@Composable
private fun ReleaseItemEditor(
    index: Int,
    item: ReleaseNoteItemDraft,
    isFirst: Boolean,
    isLast: Boolean,
    titleError: String?,
    onChange: (ReleaseNoteItemDraft) -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(AdminDimens.paddingSmall)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Item ${index + 1}", Modifier.weight(1f))
            if (!isFirst) {
                AdminPlainIconButton(Icons.Outlined.KeyboardArrowUp, "Move up", { onMove(-1) })
            }
            if (!isLast) {
                AdminPlainIconButton(Icons.Outlined.KeyboardArrowDown, "Move down", { onMove(1) })
            }
            AdminPlainIconButton(
                icon = Icons.Outlined.Delete,
                label = "Remove item",
                onClick = onRemove,
                tint = MaterialTheme.colorScheme.error,
            )
        }
        OutlinedTextField(
            value = item.title,
            onValueChange = { onChange(item.copy(title = it)) },
            label = { Text("Title") },
            singleLine = true,
            isError = titleError != null,
            supportingText = titleError?.let { { Text(it) } },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = item.body,
            onValueChange = { onChange(item.copy(body = it)) },
            label = { Text("Description (optional)") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
