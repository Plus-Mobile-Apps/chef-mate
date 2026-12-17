@file:Suppress("FunctionName")
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.plusmobileapps.chefmate.cook.impl.timer

import com.plusmobileapps.chefmate.cook.timer.CookTimer
import com.plusmobileapps.chefmate.cook.timer.CookTimerAlarmScheduler
import com.plusmobileapps.chefmate.cook.timer.StepDurationParser
import com.plusmobileapps.chefmate.util.testing.FakeDateTimeUtil
import com.russhwolf.settings.MapSettings
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlin.test.Test
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher

class FakeCookTimerAlarmScheduler : CookTimerAlarmScheduler {
    val scheduled = mutableMapOf<String, CookTimer>()
    val cancelled = mutableListOf<String>()

    override suspend fun schedule(timer: CookTimer) {
        // A paused timer has no alarm pending.
        if (timer.isPaused) scheduled.remove(timer.id) else scheduled[timer.id] = timer
    }

    override suspend fun cancel(timerId: String) {
        scheduled.remove(timerId)
        cancelled += timerId
    }
}

class CookTimerRepositoryImplTest {

    private val clock = FakeDateTimeUtil()
    private val settings = MapSettings()
    private val scheduler = FakeCookTimerAlarmScheduler()

    private fun repository() =
        CookTimerRepositoryImpl(settings, clock, scheduler, UnconfinedTestDispatcher())

    private val bake = StepDurationParser.parse("Bake 25 minutes").single()
    private val simmer = StepDurationParser.parse("Simmer 10–15 min").single()
    private val now
        get() = clock.fakeNow.toEpochMilliseconds()

    private fun CookTimerRepositoryImpl.startBake() =
        start(recipeId = 1, recipeTitle = "Lasagna", stepIndex = 2, stepNumber = 3, duration = bake)

    @Test
    fun When_started_Then_counts_down_from_low_end_and_schedules_alarm() {
        val repo = repository()
        repo.start(1, "Soup", stepIndex = 0, stepNumber = 1, duration = simmer)

        val timer = repo.timers.value.single()
        timer.label shouldBe "10–15 min"
        timer.endsAtMillis shouldBe now + 10.minutes.inWholeMilliseconds
        scheduler.scheduled[timer.id] shouldBe timer
    }

    @Test
    fun When_started_twice_Then_one_timer() {
        val repo = repository()
        repo.startBake()
        repo.startBake()
        repo.timers.value.size shouldBe 1
    }

    @Test
    fun When_paused_and_resumed_Then_keeps_remaining_time_and_reschedules() {
        val repo = repository()
        repo.startBake()
        val id = repo.timers.value.single().id

        clock.fakeNow += 5.minutes
        repo.toggle(id)
        repo.timers.value.single().pausedRemainingMillis shouldBe 20.minutes.inWholeMilliseconds
        scheduler.scheduled.containsKey(id) shouldBe false

        clock.fakeNow += 1.hours
        repo.toggle(id)
        val resumed = repo.timers.value.single()
        resumed.isPaused shouldBe false
        resumed.endsAtMillis shouldBe now + 20.minutes.inWholeMilliseconds
        scheduler.scheduled[id] shouldBe resumed
    }

    @Test
    fun When_minute_added_to_running_timer_Then_ends_a_minute_later_and_reschedules() {
        val repo = repository()
        repo.startBake()
        val id = repo.timers.value.single().id

        repo.addMinute(id)

        val timer = repo.timers.value.single()
        timer.endsAtMillis shouldBe now + 26.minutes.inWholeMilliseconds
        scheduler.scheduled[id] shouldBe timer
    }

    @Test
    fun When_minute_added_to_paused_timer_Then_more_time_left_and_still_paused() {
        val repo = repository()
        repo.startBake()
        val id = repo.timers.value.single().id
        repo.toggle(id)

        repo.addMinute(id)

        repo.timers.value.single().pausedRemainingMillis shouldBe 26.minutes.inWholeMilliseconds
        scheduler.scheduled.containsKey(id) shouldBe false
    }

    @Test
    fun When_minute_added_to_finished_timer_Then_runs_one_more_minute() {
        val repo = repository()
        repo.startBake()
        val id = repo.timers.value.single().id
        clock.fakeNow += 30.minutes

        repo.addMinute(id)

        val timer = repo.timers.value.single()
        timer.isFinished(now) shouldBe false
        timer.endsAtMillis shouldBe now + 1.minutes.inWholeMilliseconds
        scheduler.scheduled[id] shouldBe timer
    }

    @Test
    fun When_alarms_rescheduled_Then_only_running_timers_rearmed() {
        val repo = repository()
        repo.startBake()
        repo.start(2, "Soup", stepIndex = 0, stepNumber = 1, duration = simmer)
        val soup = repo.timers.value.first { it.recipeId == 2L }.id
        repo.toggle(soup)
        scheduler.scheduled.clear()

        repo.rescheduleAlarms()

        scheduler.scheduled.values.map { it.recipeId } shouldBe listOf(1L)
    }

    @Test
    fun When_finished_timer_toggled_Then_cleared() {
        val repo = repository()
        repo.startBake()
        val id = repo.timers.value.single().id

        clock.fakeNow += 26.minutes
        repo.toggle(id)

        repo.timers.value.shouldBeEmpty()
        scheduler.cancelled shouldBe listOf(id)
    }

    @Test
    fun When_dismiss_all_Then_every_alarm_cancelled() {
        val repo = repository()
        repo.startBake()
        repo.start(2, "Soup", stepIndex = 0, stepNumber = 1, duration = simmer)

        repo.dismissAll()

        repo.timers.value.shouldBeEmpty()
        scheduler.scheduled.size shouldBe 0
    }

    @Test
    fun When_recreated_Then_timers_restored_and_running_ones_rescheduled() {
        repository().apply {
            startBake()
            start(2, "Soup", stepIndex = 0, stepNumber = 1, duration = simmer)
            toggle(timers.value.first { it.recipeId == 2L }.id)
        }
        scheduler.scheduled.clear()

        val restored = repository()

        restored.timers.value.map { it.recipeId } shouldBe listOf(1L, 2L)
        scheduler.scheduled.keys shouldBe setOf(restored.timers.value.first().id)
    }

    @Test
    fun When_recreated_long_after_finishing_Then_stale_timer_dropped() {
        repository().startBake()
        clock.fakeNow += 8.hours
        repository().timers.value.shouldBeEmpty()
    }

    @Test
    fun When_several_running_Then_soonest_first() {
        val repo = repository()
        repo.startBake()
        repo.start(2, "Soup", stepIndex = 0, stepNumber = 1, duration = simmer)
        repo.timers.value.map { it.recipeId } shouldBe listOf(2L, 1L)
    }

    @Test
    fun When_running_timer_edited_Then_ends_after_new_time_and_reschedules() {
        val repo = repository()
        repo.startBake()
        val id = repo.timers.value.single().id

        clock.fakeNow += 5.minutes
        repo.setRemaining(id, 8.minutes.inWholeMilliseconds)

        val timer = repo.timers.value.single()
        timer.isPaused shouldBe false
        timer.endsAtMillis shouldBe now + 8.minutes.inWholeMilliseconds
        scheduler.scheduled[id] shouldBe timer
    }

    @Test
    fun When_paused_timer_edited_Then_new_time_left_and_still_paused() {
        val repo = repository()
        repo.startBake()
        val id = repo.timers.value.single().id
        repo.toggle(id)

        repo.setRemaining(id, 3.minutes.inWholeMilliseconds)

        repo.timers.value.single().pausedRemainingMillis shouldBe 3.minutes.inWholeMilliseconds
        scheduler.scheduled.containsKey(id) shouldBe false
    }

    @Test
    fun When_finished_timer_edited_Then_runs_again() {
        val repo = repository()
        repo.startBake()
        val id = repo.timers.value.single().id

        clock.fakeNow += 30.minutes
        repo.setRemaining(id, 2.minutes.inWholeMilliseconds)

        val timer = repo.timers.value.single()
        timer.isFinished(now) shouldBe false
        timer.remainingMillis(now) shouldBe 2.minutes.inWholeMilliseconds
    }

    @Test
    fun When_edited_to_zero_Then_keeps_one_second() {
        val repo = repository()
        repo.startBake()
        val id = repo.timers.value.single().id

        repo.setRemaining(id, 0)

        repo.timers.value.single().remainingMillis(now) shouldBe 1_000L
    }
}
