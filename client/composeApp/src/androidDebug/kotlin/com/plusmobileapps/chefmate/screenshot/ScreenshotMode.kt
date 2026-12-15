package com.plusmobileapps.chefmate.screenshot

import android.content.Context
import android.content.Intent
import com.plusmobileapps.chefmate.di.AndroidAppGraph
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.runBlocking

/**
 * Screenshot mode for `fastlane android screenshots`, which launches the app with `--ez
 * screenshotMode true` (plus `--ez screenshotGridView true` for the title shot, and a `chefmate://`
 * deep link where a screen has one). Debug builds only: src/androidRelease has a stub that always
 * returns null.
 */
internal object ScreenshotMode {
    private const val EXTRA_SCREENSHOT_MODE = "screenshotMode"
    private const val EXTRA_GRID_VIEW = "screenshotGridView"

    /** The seeded screenshot graph if [launchIntent] asks for screenshot mode, else null. */
    fun createGraph(context: Context, launchIntent: Intent?): AndroidAppGraph? {
        if (launchIntent?.getBooleanExtra(EXTRA_SCREENSHOT_MODE, false) != true) return null
        val graph =
            createGraphFactory<AndroidScreenshotApplicationComponent.Factory>().create(context)
        // Seeding only touches the in-memory database and fakes, so blocking launch for it is
        // quick, and the first frame is already populated.
        runBlocking {
            ScreenshotSeeder.seed(
                graph = graph,
                // Coil loads android_asset URLs; the photos are debug-only assets (see
                // composeApp/build.gradle.kts), shared with the iOS screenshot fixtures.
                photoUrl = { name -> "file:///android_asset/screenshot_fixture_$name.jpg" },
                gridView = launchIntent.getBooleanExtra(EXTRA_GRID_VIEW, false),
            )
        }
        return graph
    }
}
