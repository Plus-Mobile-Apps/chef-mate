package com.plusmobileapps.chefmate.cook.impl.timer

import co.touchlab.kermit.Logger
import com.plusmobileapps.chefmate.cook.timer.CookTimer
import com.plusmobileapps.chefmate.cook.timer.CookTimerAlarmScheduler
import com.plusmobileapps.chefmate.cook.timer.CookTimerRepository
import com.plusmobileapps.chefmate.cook.timer.StepDuration
import com.plusmobileapps.chefmate.di.AppScope
import com.plusmobileapps.chefmate.di.Main
import com.plusmobileapps.chefmate.util.DateTimeUtil
import com.russhwolf.settings.Settings
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class CookTimerRepositoryImpl(
    private val settings: Settings,
    private val dateTimeUtil: DateTimeUtil,
    private val alarmScheduler: CookTimerAlarmScheduler,
    @Main mainContext: CoroutineContext,
) : CookTimerRepository {

    // Scheduling is fire-and-forget; launching on main keeps cancel/schedule calls in order.
    private val scope = CoroutineScope(SupervisorJob() + mainContext)

    private val _timers = MutableStateFlow(load())
    override val timers: StateFlow<List<CookTimer>> = _timers.asStateFlow()

    init {
        // Re-arm what's still running: Android drops alarms on reboot, and rescheduling an existing
        // id just replaces it.
        rescheduleAlarms()
    }

    override fun rescheduleAlarms() {
        val now = nowMillis()
        _timers.value
            .filter { !it.isPaused && !it.isFinished(now) }
            .forEach { timer -> scope.launch { alarmScheduler.schedule(timer) } }
    }

    override fun start(
        recipeId: Long,
        recipeTitle: String,
        stepIndex: Int,
        stepNumber: Int,
        duration: StepDuration,
    ) {
        val id = CookTimer.idFor(recipeId, stepIndex, duration)
        if (_timers.value.any { it.id == id }) return
        val durationMillis = duration.minSeconds * 1000
        val timer =
            CookTimer(
                id = id,
                recipeId = recipeId,
                recipeTitle = recipeTitle,
                stepNumber = stepNumber,
                label = duration.text,
                durationMillis = durationMillis,
                endsAtMillis = nowMillis() + durationMillis,
            )
        update(_timers.value + timer)
        scope.launch { alarmScheduler.schedule(timer) }
    }

    override fun toggle(id: String) {
        val timer = _timers.value.firstOrNull { it.id == id } ?: return
        val now = nowMillis()
        if (timer.isFinished(now)) {
            dismiss(id)
            return
        }
        val toggled =
            if (timer.isPaused) {
                timer.copy(
                    endsAtMillis = now + (timer.pausedRemainingMillis ?: 0),
                    pausedRemainingMillis = null,
                )
            } else {
                timer.copy(pausedRemainingMillis = timer.remainingMillis(now))
            }
        replace(toggled)
    }

    override fun addMinute(id: String) {
        val timer = _timers.value.firstOrNull { it.id == id } ?: return
        val now = nowMillis()
        val extended =
            when {
                timer.isPaused ->
                    timer.copy(pausedRemainingMillis = (timer.pausedRemainingMillis ?: 0) + MINUTE)
                // Done: one more minute from now ("needs another minute").
                timer.isFinished(now) -> timer.copy(endsAtMillis = now + MINUTE)
                else -> timer.copy(endsAtMillis = timer.endsAtMillis + MINUTE)
            }
        replace(extended)
    }

    override fun setRemaining(id: String, remainingMillis: Long) {
        val timer = _timers.value.firstOrNull { it.id == id } ?: return
        val remaining = remainingMillis.coerceAtLeast(SECOND)
        val edited =
            if (timer.isPaused) {
                timer.copy(durationMillis = remaining, pausedRemainingMillis = remaining)
            } else {
                timer.copy(durationMillis = remaining, endsAtMillis = nowMillis() + remaining)
            }
        replace(edited)
    }

    private fun replace(timer: CookTimer) {
        update(_timers.value.map { if (it.id == timer.id) timer else it })
        scope.launch { alarmScheduler.schedule(timer) }
    }

    override fun dismiss(id: String) {
        if (_timers.value.none { it.id == id }) return
        update(_timers.value.filterNot { it.id == id })
        scope.launch { alarmScheduler.cancel(id) }
    }

    override fun dismissAll() {
        val ids = _timers.value.map { it.id }
        if (ids.isEmpty()) return
        update(emptyList())
        scope.launch { ids.forEach { alarmScheduler.cancel(it) } }
    }

    private fun update(timers: List<CookTimer>) {
        val sorted = timers.sortedWith(SOONEST_FIRST)
        _timers.value = sorted
        settings.putString(KEY_TIMERS, json.encodeToString(serializer, sorted))
    }

    private fun load(): List<CookTimer> {
        val raw = settings.getStringOrNull(KEY_TIMERS) ?: return emptyList()
        val decoded = runCatching {
            json.decodeFromString(serializer, raw)
        }
            .onFailure { Logger.w(it) { "Dropping unreadable cook timers" } }
            .getOrDefault(emptyList())
        // Forget timers that finished long ago (e.g. the app was killed and not reopened).
        val cutoff = nowMillis() - STALE_AFTER_MILLIS
        return decoded.filter { it.isPaused || it.endsAtMillis > cutoff }.sortedWith(SOONEST_FIRST)
    }

    private fun nowMillis(): Long = dateTimeUtil.now.toEpochMilliseconds()

    private companion object {
        const val KEY_TIMERS = "cook_mode_timers"
        const val STALE_AFTER_MILLIS = 6L * 60 * 60 * 1000
        const val SECOND = 1_000L
        const val MINUTE = 60_000L
        val json = Json { ignoreUnknownKeys = true }
        val serializer = ListSerializer(CookTimer.serializer())

        /** Running timers by end time, then paused ones by time left — what ends next is first. */
        val SOONEST_FIRST =
            compareBy<CookTimer> { it.isPaused }
                .thenBy { it.pausedRemainingMillis ?: it.endsAtMillis }
    }
}
