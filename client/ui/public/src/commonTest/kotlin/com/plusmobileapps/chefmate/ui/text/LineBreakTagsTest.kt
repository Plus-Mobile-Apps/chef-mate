package com.plusmobileapps.chefmate.ui.text

import io.kotest.matchers.shouldBe
import kotlin.test.Test

class LineBreakTagsTest {

    @Test
    fun textWithoutTagsIsUnchanged() {
        "1 cup flour\n2 eggs\n\n- pinch of salt".withoutLineBreakTags() shouldBe
            "1 cup flour\n2 eggs\n\n- pinch of salt"
    }

    @Test
    fun standaloneTagBecomesBlankLine() {
        "Step one\n\n<br>".withoutLineBreakTags() shouldBe "Step one\n\n"
    }

    @Test
    fun consecutiveTagsEachBecomeBlankLines() {
        "Step one\n\n<br>\n<br>".withoutLineBreakTags() shouldBe "Step one\n\n\n"
    }

    @Test
    fun tagIsStrippedFromALineThatKeepsItsText() {
        "Step one<br>".withoutLineBreakTags() shouldBe "Step one"
    }
}
