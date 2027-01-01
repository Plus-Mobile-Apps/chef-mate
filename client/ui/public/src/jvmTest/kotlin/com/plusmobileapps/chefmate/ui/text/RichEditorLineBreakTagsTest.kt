package com.plusmobileapps.chefmate.ui.text

import com.mohamedrejeb.richeditor.model.RichTextState
import io.kotest.matchers.shouldBe
import kotlin.test.Test

/**
 * [withoutLineBreakTags] against the real rich text library. JVM-only because the library has no
 * macOS artifact, so `commonTest` can't reference it.
 */
class RichEditorLineBreakTagsTest {

    /**
     * The bug this normalization exists for: pressing enter twice at the end of a field left a
     * literal `<br>` in the stored text that reappeared as fast as it was deleted.
     */
    @Test
    fun trailingBlankParagraphsDoNotSerializeToATag() {
        val state = RichTextState()
        state.setMarkdown("Step one\n\n")

        state.toMarkdown() shouldBe "Step one\n\n<br>"
        state.toMarkdown().withoutLineBreakTags() shouldBe "Step one\n\n"
    }

    /**
     * The editor feeds the normalized markdown straight back into the rich editor when the value
     * changes externally, so normalizing must be a fixed point — otherwise the two halves of the
     * sync fight each other on every keystroke.
     */
    @Test
    fun normalizedMarkdownRoundTripsThroughTheRichEditor() {
        listOf(
                "",
                "Step one",
                "1 cup flour\n2 eggs",
                "Step one\n\n",
                "- a\n- b\n- c",
                "1. a\n2. b",
                "**bold** step\nplain step",
            )
            .forEach { markdown ->
                val state = RichTextState()
                state.setMarkdown(markdown)

                state.toMarkdown().withoutLineBreakTags() shouldBe markdown
            }
    }
}
