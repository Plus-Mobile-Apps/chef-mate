package com.plusmobileapps.chefmate.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.Flow

/**
 * The WYSIWYG half of [PlusMarkdownEditor], behind an interface because the library that implements
 * it (compose-rich-editor) publishes no native macOS artifact. Android, iOS, and desktop share the
 * library-backed implementation in `src/richEditorMain`.
 */
internal interface RichMarkdownState {
    /** Emits now and after every edit or formatting change; read [toMarkdown] for the new text. */
    val edits: Flow<Unit>

    fun setMarkdown(markdown: String)

    fun toMarkdown(): String

    fun toggleBold()

    fun toggleItalic()

    fun toggleBulletList()

    fun toggleNumberedList()

    fun addLink(label: String, url: String)
}

@Composable internal expect fun rememberRichMarkdownState(): RichMarkdownState

/** The editable field rendering [state]. */
@Composable
internal expect fun RichMarkdownField(
    state: RichMarkdownState,
    placeholder: @Composable () -> Unit,
    modifier: Modifier,
)
