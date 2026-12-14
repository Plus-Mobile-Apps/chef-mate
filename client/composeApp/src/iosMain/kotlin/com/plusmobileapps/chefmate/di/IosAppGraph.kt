package com.plusmobileapps.chefmate.di

import com.plusmobileapps.chefmate.ApplicationComponent
import com.plusmobileapps.chefmate.CookTimerBridge
import com.plusmobileapps.chefmate.WatchDataBridge
import com.plusmobileapps.chefmate.settings.BetaPreferences

/**
 * What [com.plusmobileapps.chefmate.RootBlocProvider] needs from an iOS app graph. Both the real
 * [IosApplicationComponent] and the debug-only
 * [com.plusmobileapps.chefmate.screenshot.IosScreenshotApplicationComponent] implement it, so the
 * launch path is the same whichever graph backs it.
 */
interface IosAppGraph : ApplicationComponent {
    /** Serves grocery data to the watch companion and applies its actions. */
    val watchDataBridge: WatchDataBridge

    /** Feeds Cook Mode timers to the Swift Live Activity. */
    val cookTimerBridge: CookTimerBridge

    /** Read by [com.plusmobileapps.chefmate.RootBlocProvider] to pick the launch UI shell. */
    val betaPreferences: BetaPreferences
}
