package com.plusmobileapps.chefmate.cook.voice

/** What a cook can say to move through the step-by-step walkthrough hands-free. */
enum class CookVoiceCommand {
    /** "Next", "continue", "got it": the next ingredient or step, like the Next button. */
    Next,

    /** "Back", "previous", "go back": the previous ingredient or step, like the Back button. */
    Back,

    /** "Skip", "start cooking": leave mise en place for the first step. */
    Skip,
}

/**
 * Turns what the speech recognizer heard into a [CookVoiceCommand]. Shared by the Android listener
 * and the native iOS one so both understand the same words.
 */
object CookVoiceCommands {

    /**
     * Longest utterance still taken as a command. The microphone stays open while cooking, so a
     * sentence that happens to contain "next" ("what's next for dinner tonight") is conversation,
     * not a command.
     */
    const val MAX_WORDS = 4

    private val PHRASES: List<Pair<List<String>, CookVoiceCommand>> =
        listOf(
            // Longer phrases first, so "skip to steps" isn't read as something shorter.
            listOf("start", "cooking") to CookVoiceCommand.Skip,
            listOf("lets", "cook") to CookVoiceCommand.Skip,
            listOf("go", "back") to CookVoiceCommand.Back,
            listOf("got", "it") to CookVoiceCommand.Next,
            listOf("skip") to CookVoiceCommand.Skip,
            listOf("next") to CookVoiceCommand.Next,
            listOf("continue") to CookVoiceCommand.Next,
            listOf("forward") to CookVoiceCommand.Next,
            listOf("back") to CookVoiceCommand.Back,
            listOf("previous") to CookVoiceCommand.Back,
        )

    private val WORD = Regex("[a-z]+")

    /** The command in [heard], or null when it holds none or is too long to be one. */
    fun parse(heard: String): CookVoiceCommand? {
        val words = WORD.findAll(heard.lowercase().replace("'", "")).map { it.value }.toList()
        if (words.isEmpty() || words.size > MAX_WORDS) return null
        return PHRASES.firstOrNull { (phrase, _) -> words.containsPhrase(phrase) }?.second
    }

    private fun List<String>.containsPhrase(phrase: List<String>): Boolean =
        (0..size - phrase.size).any { start ->
            phrase.indices.all { this[start + it] == phrase[it] }
        }
}
