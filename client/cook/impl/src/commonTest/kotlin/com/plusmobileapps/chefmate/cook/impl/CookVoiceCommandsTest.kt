@file:Suppress("FunctionName")

package com.plusmobileapps.chefmate.cook.impl

import com.plusmobileapps.chefmate.cook.voice.CookVoiceCommand
import com.plusmobileapps.chefmate.cook.voice.CookVoiceCommands
import io.kotest.matchers.shouldBe
import kotlin.test.Test

class CookVoiceCommandsTest {

    @Test
    fun When_next_said_Then_next() {
        CookVoiceCommands.parse("next") shouldBe CookVoiceCommand.Next
        CookVoiceCommands.parse("Next step.") shouldBe CookVoiceCommand.Next
        CookVoiceCommands.parse("okay continue") shouldBe CookVoiceCommand.Next
        CookVoiceCommands.parse("Got it!") shouldBe CookVoiceCommand.Next
    }

    @Test
    fun When_back_said_Then_back() {
        CookVoiceCommands.parse("back") shouldBe CookVoiceCommand.Back
        CookVoiceCommands.parse("Go back") shouldBe CookVoiceCommand.Back
        CookVoiceCommands.parse("previous one") shouldBe CookVoiceCommand.Back
    }

    @Test
    fun When_skip_or_start_cooking_said_Then_skip() {
        CookVoiceCommands.parse("skip") shouldBe CookVoiceCommand.Skip
        CookVoiceCommands.parse("Skip to steps") shouldBe CookVoiceCommand.Skip
        CookVoiceCommands.parse("Start cooking") shouldBe CookVoiceCommand.Skip
        CookVoiceCommands.parse("Let's cook") shouldBe CookVoiceCommand.Skip
    }

    @Test
    fun When_a_longer_sentence_mentions_a_command_Then_ignored_as_conversation() {
        CookVoiceCommands.parse("what's next for dinner tonight") shouldBe null
        CookVoiceCommands.parse("I'll be right back with the groceries") shouldBe null
    }

    @Test
    fun When_nothing_or_other_words_said_Then_no_command() {
        CookVoiceCommands.parse("") shouldBe null
        CookVoiceCommands.parse("hello there") shouldBe null
        CookVoiceCommands.parse("nexus") shouldBe null
    }
}
