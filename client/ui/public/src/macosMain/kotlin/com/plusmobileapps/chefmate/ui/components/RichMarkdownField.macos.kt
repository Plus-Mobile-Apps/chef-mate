@file:Suppress("ktlint:standard:filename")

package com.plusmobileapps.chefmate.ui.components

import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.plusmobileapps.chefmate.ui.text.BOLD_MARKER
import com.plusmobileapps.chefmate.ui.text.ITALIC_MARKER
import com.plusmobileapps.chefmate.ui.text.insertMarkdownLink
import com.plusmobileapps.chefmate.ui.text.toggleBulletList
import com.plusmobileapps.chefmate.ui.text.toggleInlineMarker
import com.plusmobileapps.chefmate.ui.text.toggleNumberedList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * compose-rich-editor has no macOS artifact, so this edits the markdown source directly. The macOS
 * app never shows it: recipe editing there is SwiftUI (`MarkdownEditorField.swift`).
 */
private class PlainMarkdownState : RichMarkdownState {
    var value by mutableStateOf(TextFieldValue())

    override val edits: Flow<Unit>
        get() = snapshotFlow { value.text }.map {}

    override fun setMarkdown(markdown: String) {
        value = TextFieldValue(markdown, TextRange(markdown.length))
    }

    override fun toMarkdown(): String = value.text

    override fun toggleBold() {
        value = value.toggleInlineMarker(BOLD_MARKER)
    }

    override fun toggleItalic() {
        value = value.toggleInlineMarker(ITALIC_MARKER)
    }

    override fun toggleBulletList() {
        value = value.toggleBulletList()
    }

    override fun toggleNumberedList() {
        value = value.toggleNumberedList()
    }

    override fun addLink(label: String, url: String) {
        value = value.insertMarkdownLink(label, url)
    }
}

@Composable
internal actual fun rememberRichMarkdownState(): RichMarkdownState = remember {
    PlainMarkdownState()
}

@Composable
internal actual fun RichMarkdownField(
    state: RichMarkdownState,
    placeholder: @Composable () -> Unit,
    modifier: Modifier,
) {
    val plainState = state as PlainMarkdownState
    OutlinedTextField(
        value = plainState.value,
        onValueChange = { plainState.value = it },
        placeholder = placeholder,
        modifier = modifier,
    )
}
