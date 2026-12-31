@file:OptIn(ExperimentalTestApi::class)

package com.plusmobileapps.chefmate.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Drives [PlusTextField] with a caller that records edits and lets each test decide when (and
 * whether) they come back as `value`, standing in for a Bloc whose round trip is slower than the
 * typing.
 */
class PlusTextFieldTest {

    private var value by mutableStateOf("")
    private val edits = mutableListOf<String>()

    @Test
    fun delayedEchoesDoNotDropNewerCharacters() = runFieldTest {
        "curry".forEach { type(it.toString()) }
        assertEquals(listOf("c", "cu", "cur", "curr", "curry"), edits)

        edits.toList().forEach { echo ->
            receive(echo)
            assertField("curry")
        }
        assertEquals(5, edits.size, "echoes must not notify the caller again")
    }

    @Test
    fun typingBetweenDelayedEchoesKeepsEveryCharacter() = runFieldTest {
        type("c")
        type("u")
        receive("c")
        type("r")
        receive("cu")
        receive("cur")

        assertField("cur")
        assertEquals("cur", edits.last())
    }

    @Test
    fun delayedEchoKeepsCaretPosition() = runFieldTest {
        type("a")
        type("b")
        field().performTextInputSelection(TextRange(1))
        waitForIdle()

        receive("a")
        receive("ab")

        assertField("ab", caret = 1)
    }

    @Test
    fun deletingBeforeTheEchoArrivesStillReachesTheCaller() = runFieldTest {
        type("c")
        field().performTextClearance()
        waitForIdle()
        assertEquals(listOf("c", ""), edits)

        receive("c")
        assertField("")
        receive("")
        assertField("")
    }

    @Test
    fun upstreamClearIsAdopted() = runFieldTest {
        type("curry")
        receive("curry")

        receive("")

        assertField("")
        assertEquals(listOf("curry"), edits)
    }

    @Test
    fun upstreamClearIsAdoptedWhileEchoesAreOutstanding() = runFieldTest {
        type("c")
        type("u")
        receive("c")

        receive("")

        assertField("")
    }

    @Test
    fun upstreamReplacementIsAdoptedWithCaretAtEnd() = runFieldTest {
        type("c")
        type("u")

        receive("chef@example.com")

        assertField("chef@example.com", caret = 16)
    }

    @Test
    fun upstreamChangeBackToAnEarlierEditIsAdoptedOnceInputSettles() = runFieldTest {
        type("c")
        type("u")
        // Only the latest edit is ever composed; the intermediate one was conflated away.
        receive("cu")
        mainClock.advanceTimeBy(2_000)

        receive("c")

        assertField("c")
    }

    private fun runFieldTest(block: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { PlusTextField(value = value, onValueChange = { edits += it }) }
        waitForIdle()
        block()
    }

    private fun ComposeUiTest.field() = onNode(hasSetTextAction())

    private fun ComposeUiTest.type(text: String) {
        field().performTextInput(text)
        waitForIdle()
    }

    private fun ComposeUiTest.receive(upstream: String) {
        value = upstream
        waitForIdle()
    }

    private fun ComposeUiTest.assertField(text: String, caret: Int = text.length) {
        val config = field().fetchSemanticsNode().config
        assertEquals(text, config.getOrNull(SemanticsProperties.EditableText)?.text)
        assertEquals(TextRange(caret), config.getOrNull(SemanticsProperties.TextSelectionRange))
    }
}
