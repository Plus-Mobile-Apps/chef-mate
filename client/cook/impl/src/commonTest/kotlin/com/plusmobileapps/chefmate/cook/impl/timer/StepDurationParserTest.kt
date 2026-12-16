@file:Suppress("FunctionName")

package com.plusmobileapps.chefmate.cook.impl.timer

import com.plusmobileapps.chefmate.cook.timer.StepDurationParser
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlin.test.Test

class StepDurationParserTest {

    private fun single(text: String): Triple<String, Long, Long> {
        val found = StepDurationParser.parse(text)
        found.size shouldBe 1
        return found.single().let { Triple(it.text, it.minSeconds, it.maxSeconds) }
    }

    @Test
    fun When_plain_minutes_Then_found() {
        single("Bake 25 minutes until golden.") shouldBe Triple("25 minutes", 1500L, 1500L)
    }

    @Test
    fun When_en_dash_range_with_abbreviation_Then_low_and_high() {
        single("Simmer 10–15 min, stirring.") shouldBe Triple("10–15 min", 600L, 900L)
    }

    @Test
    fun When_hyphen_and_word_ranges_Then_found() {
        single("Cook 2-3 minutes per side") shouldBe Triple("2-3 minutes", 120L, 180L)
        single("Roast for 3 to 4 hours or overnight") shouldBe
            Triple("3 to 4 hours", 10800L, 14400L)
        single("Stir 1 or 2 mins") shouldBe Triple("1 or 2 mins", 60L, 120L)
    }

    @Test
    fun When_compound_duration_Then_summed() {
        single("Braise 1 hour 30 minutes") shouldBe Triple("1 hour 30 minutes", 5400L, 5400L)
        single("Bake 1 hr and 15 min.") shouldBe Triple("1 hr and 15 min", 4500L, 4500L)
    }

    @Test
    fun When_fractions_and_words_Then_parsed() {
        single("Proof 1 1/2 hours") shouldBe Triple("1 1/2 hours", 5400L, 5400L)
        single("Proof 1½ hours") shouldBe Triple("1½ hours", 5400L, 5400L)
        single("Chill for half an hour") shouldBe Triple("half an hour", 1800L, 1800L)
        single("Bake an hour and a half") shouldBe Triple("an hour and a half", 5400L, 5400L)
        single("Boil for five minutes") shouldBe Triple("five minutes", 300L, 300L)
        single("Whisk 30 seconds") shouldBe Triple("30 seconds", 30L, 30L)
    }

    @Test
    fun When_hyphenated_adjective_Then_found() {
        single("Give it a 10-minute rest.") shouldBe Triple("10-minute", 600L, 600L)
    }

    @Test
    fun When_several_durations_Then_each_found_in_order() {
        val found =
            StepDurationParser.parse("Bake covered 25 minutes, then uncovered 10 minutes more.")
        found.map { it.text } shouldBe listOf("25 minutes", "10 minutes")
        found.map { it.minSeconds } shouldBe listOf(1500L, 600L)
    }

    @Test
    fun When_same_unit_follows_Then_not_merged() {
        StepDurationParser.parse("Stir 5 minutes 2 minutes").map { it.minSeconds } shouldBe
            listOf(300L, 120L)
    }

    @Test
    fun When_no_duration_Then_empty() {
        StepDurationParser.parse("Preheat the oven to 350°F and grease a 9x13 pan.").shouldBeEmpty()
        StepDurationParser.parse("Add a few minutes later, salt to taste.").shouldBeEmpty()
        StepDurationParser.parse("Cut into 2m strips and 5s pieces").shouldBeEmpty()
    }

    @Test
    fun When_number_is_part_of_a_word_Then_ignored() {
        StepDurationParser.parse("Use the salmon hour-long marinade").shouldBeEmpty()
    }

    @Test
    fun When_absurdly_long_Then_ignored() {
        StepDurationParser.parse("Cure for 72 hours").shouldBeEmpty()
    }

    @Test
    fun When_match_Then_range_points_into_source() {
        val text = "Then bake 25 minutes."
        val found = StepDurationParser.parse(text).single()
        text.substring(found.start, found.endExclusive) shouldBe "25 minutes"
    }
}
