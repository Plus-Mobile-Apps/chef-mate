package com.plusmobileapps.chefmate

import com.plusmobileapps.chefmate.cook.timer.CookTimer
import com.plusmobileapps.chefmate.cook.timer.CookTimerRepository
import com.plusmobileapps.chefmate.di.AppScope
import com.plusmobileapps.chefmate.di.Main
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Feeds the Cook Mode timers to Swift's `CookTimerLiveActivityManager`, which mirrors them into a
 * Live Activity (Lock Screen + Dynamic Island). ActivityKit is Swift-only, so Kotlin can't drive it
 * directly; this hands Swift the app-scoped [CookTimerRepository] state instead, the same way
 * [WatchDataBridge] serves the watch.
 */
@Inject
@SingleIn(AppScope::class)
class CookTimerBridge(
    private val repository: CookTimerRepository,
    @Main mainContext: CoroutineContext,
) {
    private val scope = CoroutineScope(SupervisorJob() + mainContext)

    /**
     * Calls [onChange] on the main thread with every timer, soonest-ending first, now and whenever
     * they change. Returns a cancel function.
     */
    fun observe(onChange: (List<CookTimer>) -> Unit): () -> Unit {
        val job = scope.launch { repository.timers.collect { onChange(it) } }
        return { job.cancel() }
    }
}
