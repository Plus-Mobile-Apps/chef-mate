package com.plusmobileapps.chefmate.cook.timer

import kotlin.math.roundToLong

/**
 * A cooking duration spotted in a recipe step, e.g. "bake **25 minutes**" or "simmer **10–15
 * min**".
 *
 * @property start index of the first character of the phrase in the step text.
 * @property endExclusive index just past the phrase.
 * @property text the phrase as the author wrote it, used as the timer chip's label.
 * @property minSeconds the duration, or the low end of a range. Timers count this down: for "25–30
 *   minutes" it's better to check early than to overcook.
 * @property maxSeconds the high end of a range; equal to [minSeconds] for a single duration.
 */
data class StepDuration(
    val start: Int,
    val endExclusive: Int,
    val text: String,
    val minSeconds: Long,
    val maxSeconds: Long,
) {
    val isRange: Boolean
        get() = maxSeconds > minSeconds
}

/**
 * Finds durations in free-form recipe directions so Cook Mode can offer a tap-to-start timer.
 *
 * Understands digits ("25"), decimals ("1.5"), fractions ("1 1/2", "½", "1½"), small number words
 * ("a", "an", "one" … "twelve", "half an"), ranges ("10-15", "10–15", "10 to 15", "1 or 2"),
 * compound durations ("1 hour 30 minutes", "1 hr and 15 min"), "an hour and a half", and hyphenated
 * adjectives ("a 10-minute rest"). Units are hours, minutes, and seconds in their common spellings
 * (`hour/hours/hr/hrs`, `minute/minutes/min/mins`, `second/seconds/sec/secs`). Single-letter units
 * ("10m") are deliberately ignored: they collide with metres and sizes too often.
 */
object StepDurationParser {

    /** Every duration in [text], in order of appearance. */
    fun parse(text: String): List<StepDuration> {
        val results = mutableListOf<StepDuration>()
        var from = 0
        while (from < text.length) {
            val match = DURATION_REGEX.find(text, from) ?: break
            val parsed = toDuration(text, match)
            if (parsed == null) {
                from = match.range.first + 1
                continue
            }
            results += parsed
            from = parsed.endExclusive
        }
        return results
    }

    private fun toDuration(text: String, match: MatchResult): StepDuration? {
        val groups = match.groups
        val firstValue = parseNumber(groups[1]!!.value) ?: return null
        val secondValue = groups[2]?.let { parseNumber(it.value) ?: return null }
        val unitGroup = groups[3]!!
        val unitSeconds = unitSeconds(unitGroup.value) ?: return null
        val half = if (groups[4] != null) 0.5 else 0.0

        var end = (groups[4] ?: unitGroup).range.last + 1
        var extraSeconds = 0.0
        val compoundNumber = groups[5]
        val compoundUnit = groups[6]
        if (compoundNumber != null && compoundUnit != null) {
            val compoundValue = parseNumber(compoundNumber.value)
            val compoundUnitSeconds = unitSeconds(compoundUnit.value)
            // Only fold in a strictly smaller unit ("1 hour 30 minutes"); "5 minutes 2 minutes"
            // isn't one duration, so leave the second for the next pass.
            if (
                compoundValue != null &&
                    compoundUnitSeconds != null &&
                    compoundUnitSeconds < unitSeconds
            ) {
                extraSeconds = compoundValue * compoundUnitSeconds
                end = compoundUnit.range.last + 1
            }
        }

        val low = ((firstValue + half) * unitSeconds + extraSeconds).roundToLong()
        val high = (((secondValue ?: firstValue) + half) * unitSeconds + extraSeconds).roundToLong()
        val minSeconds = minOf(low, high)
        val maxSeconds = maxOf(low, high)
        if (minSeconds <= 0 || maxSeconds > MAX_SECONDS) return null

        val start = match.range.first
        return StepDuration(
            start = start,
            endExclusive = end,
            text = text.substring(start, end).trim(),
            minSeconds = minSeconds,
            maxSeconds = maxSeconds,
        )
    }

    private fun unitSeconds(unit: String): Long? {
        val normalized = unit.lowercase()
        return when {
            normalized.startsWith("h") -> 3600
            normalized.startsWith("m") -> 60
            normalized.startsWith("s") -> 1
            else -> null
        }
    }

    /** Parses one number token, e.g. "25", "1.5", "1 1/2", "1½", "½", "an", "half an". */
    internal fun parseNumber(raw: String): Double? {
        val token = raw.trim().lowercase().replace(Regex("\\s+"), " ")
        WORD_NUMBERS[token]?.let {
            return it
        }
        if (token.startsWith("half")) return 0.5
        // "1 1/2" or "1/2"
        if ('/' in token) {
            val parts = token.split(' ')
            val whole = if (parts.size == 2) parts[0].toDoubleOrNull() ?: return null else 0.0
            val (num, den) = parts.last().split('/').map { it.toDoubleOrNull() ?: return null }
            if (den == 0.0) return null
            return whole + num / den
        }
        // "1½", "1 ½", "½"
        val fraction = token.lastOrNull()?.let { UNICODE_FRACTIONS[it] }
        if (fraction != null) {
            val whole = token.dropLast(1).trim()
            return (if (whole.isEmpty()) 0.0 else whole.toDoubleOrNull() ?: return null) + fraction
        }
        return token.toDoubleOrNull()
    }

    /** Never offer a timer longer than this; "marinate 3 days" isn't a kitchen timer. */
    private const val MAX_SECONDS = 48L * 3600

    private val UNICODE_FRACTIONS =
        mapOf('½' to 0.5, '¼' to 0.25, '¾' to 0.75, '⅓' to 1.0 / 3, '⅔' to 2.0 / 3, '⅛' to 0.125)

    private val WORD_NUMBERS =
        mapOf(
            "a" to 1.0,
            "an" to 1.0,
            "one" to 1.0,
            "two" to 2.0,
            "three" to 3.0,
            "four" to 4.0,
            "five" to 5.0,
            "six" to 6.0,
            "seven" to 7.0,
            "eight" to 8.0,
            "nine" to 9.0,
            "ten" to 10.0,
            "eleven" to 11.0,
            "twelve" to 12.0,
            "fifteen" to 15.0,
            "twenty" to 20.0,
            "thirty" to 30.0,
            "forty" to 40.0,
            "forty-five" to 45.0,
            "forty five" to 45.0,
            "fifty" to 50.0,
            "sixty" to 60.0,
            "ninety" to 90.0,
        )

    private val NUMBER: String = run {
        val fractions = UNICODE_FRACTIONS.keys.joinToString("")
        // Longest words first so "forty-five" wins over "forty" and "an" over "a".
        val words =
            WORD_NUMBERS.keys
                .sortedByDescending { it.length }
                .joinToString("|") { it.replace(" ", "\\s+") }
        "(?:\\d+\\s+\\d+/\\d+|\\d+/\\d+|\\d+(?:\\.\\d+)?\\s?[$fractions]?|[$fractions]|" +
            "half(?:\\s+an?)?|(?:$words)(?![a-zA-Z]))"
    }

    private const val UNIT = "(hours?|hrs?|minutes?|mins?|seconds?|secs?)(?![a-zA-Z])"

    /**
     * Groups: 1 = number, 2 = range upper bound, 3 = unit, 4 = "and a half", 5/6 = a trailing
     * smaller-unit number and unit ("1 hour **30 minutes**").
     */
    private val DURATION_REGEX =
        Regex(
            "(?<![\\w./])($NUMBER)" +
                "(?:\\s*(?:-|–|—|to|or)\\s*($NUMBER))?" +
                "[\\s-]*$UNIT" +
                "(\\s+and\\s+a\\s+half)?" +
                "(?:\\s+(?:and\\s+)?($NUMBER)[\\s-]*$UNIT)?",
            RegexOption.IGNORE_CASE,
        )
}
