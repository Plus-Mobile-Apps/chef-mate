package com.plusmobileapps.chefmate.screenshot

import android.content.Context
import android.content.Intent
import com.plusmobileapps.chefmate.di.AndroidAppGraph

/**
 * Release builds have no screenshot mode: the fakes and seeded content are debug-only
 * (src/androidDebug), so a release build always runs against the real graph whatever it is launched
 * with.
 */
internal object ScreenshotMode {
    @Suppress("UNUSED_PARAMETER", "FunctionOnlyReturningConstant")
    fun createGraph(context: Context, launchIntent: Intent?): AndroidAppGraph? = null
}
