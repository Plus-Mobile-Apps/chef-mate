@file:OptIn(ExperimentalMaterial3Api::class)

package com.plusmobileapps.chefmate.ui.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.mohamedrejeb.richeditor.model.RichTextState
import com.mohamedrejeb.richeditor.model.rememberRichTextState
import com.mohamedrejeb.richeditor.ui.material3.OutlinedRichTextEditor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private class RichEditorMarkdownState(val richTextState: RichTextState) : RichMarkdownState {
    override val edits: Flow<Unit>
        get() = snapshotFlow { richTextState.annotatedString }.map {}

    override fun setMarkdown(markdown: String) {
        richTextState.setMarkdown(markdown)
    }

    override fun toMarkdown(): String = richTextState.toMarkdown()

    override fun toggleBold() =
        richTextState.toggleSpanStyle(SpanStyle(fontWeight = FontWeight.Bold))

    override fun toggleItalic() =
        richTextState.toggleSpanStyle(SpanStyle(fontStyle = FontStyle.Italic))

    override fun toggleBulletList() = richTextState.toggleUnorderedList()

    override fun toggleNumberedList() = richTextState.toggleOrderedList()

    override fun addLink(label: String, url: String) =
        richTextState.addLink(text = label, url = url)
}

@Composable
internal actual fun rememberRichMarkdownState(): RichMarkdownState {
    val richTextState = rememberRichTextState()
    return remember(richTextState) { RichEditorMarkdownState(richTextState) }
}

@Composable
internal actual fun RichMarkdownField(
    state: RichMarkdownState,
    placeholder: @Composable () -> Unit,
    modifier: Modifier,
) {
    OutlinedRichTextEditor(
        state = (state as RichEditorMarkdownState).richTextState,
        placeholder = { placeholder() },
        modifier = modifier,
    )
}
