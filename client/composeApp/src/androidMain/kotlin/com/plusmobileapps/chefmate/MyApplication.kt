package com.plusmobileapps.chefmate

import android.app.Application
import android.content.Intent
import com.plusmobileapps.chefmate.buildconfig.BuildConfig
import com.plusmobileapps.chefmate.cook.impl.timer.CookTimerRepositoryOwner
import com.plusmobileapps.chefmate.cook.timer.CookTimerRepository
import com.plusmobileapps.chefmate.di.AndroidAppGraph
import com.plusmobileapps.chefmate.di.AndroidApplicationComponent
import com.plusmobileapps.chefmate.screenshot.ScreenshotMode
import com.plusmobileapps.chefmate.subscription.impl.SubscriptionInitializer
import dev.zacsweers.metro.createGraphFactory

class MyApplication : Application(), CookTimerRepositoryOwner {
    private var graph: AndroidAppGraph? = null

    /**
     * The app graph, built on first use rather than in [onCreate]: [MainActivity] may first need to
     * switch the launch into screenshot mode, which only its launch intent can ask for.
     */
    val appComponent: AndroidAppGraph
        get() = appComponent(launchIntent = null)

    /**
     * The app graph, building it if this is the first use. When [launchIntent] carries the
     * screenshot-mode extra (debug builds only) the first build is the seeded screenshot graph
     * instead of the real one; once built, the graph never changes for the life of the process.
     */
    @Synchronized
    fun appComponent(launchIntent: Intent?): AndroidAppGraph =
        graph
            ?: (ScreenshotMode.createGraph(this, launchIntent) ?: createAppGraph()).also {
                graph = it
            }

    override val cookTimerRepository: CookTimerRepository
        get() = appComponent.cookTimerRepository

    private fun createAppGraph(): AndroidAppGraph {
        BugsnagInitializer(this).initialize(BuildConfig.BUGSNAG_API_KEY)
        // Before the graph: the subscription repository resolves its RevenueCat gateway on
        // creation.
        SubscriptionInitializer.initialize()
        return createGraphFactory<AndroidApplicationComponent.Factory>().create(this)
    }
}
