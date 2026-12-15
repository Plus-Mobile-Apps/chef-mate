package com.plusmobileapps.chefmate.di

import com.plusmobileapps.chefmate.ApplicationComponent
import com.plusmobileapps.chefmate.cook.timer.CookTimerRepository
import com.plusmobileapps.chefmate.grocery.data.GroceryRepository

/**
 * What the Android entry points need from an app graph. Both the real [AndroidApplicationComponent]
 * and the debug-only `AndroidScreenshotApplicationComponent` (src/androidDebug) implement it, so
 * [com.plusmobileapps.chefmate.MyApplication] serves whichever one this launch built.
 */
interface AndroidAppGraph : ApplicationComponent {
    /** Read by `BaseChefMateAppFunctionService`, which the platform binds outside any activity. */
    val groceryRepository: GroceryRepository

    /** Read by Cook Mode's timer notification actions, which can start the process. */
    val cookTimerRepository: CookTimerRepository
}
