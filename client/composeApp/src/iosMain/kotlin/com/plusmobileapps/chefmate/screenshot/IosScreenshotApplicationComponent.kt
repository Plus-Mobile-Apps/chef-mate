package com.plusmobileapps.chefmate.screenshot

import com.plusmobileapps.chefmate.auth.data.impl.SupabaseAuthenticationRepository
import com.plusmobileapps.chefmate.auth.data.impl.SupabaseModule
import com.plusmobileapps.chefmate.client.database.di.DatabaseComponent
import com.plusmobileapps.chefmate.database.Database
import com.plusmobileapps.chefmate.database.testing.createTestDatabase
import com.plusmobileapps.chefmate.di.AppScope
import com.plusmobileapps.chefmate.di.IosAppGraph
import com.plusmobileapps.chefmate.di.SettingsComponent
import com.plusmobileapps.chefmate.family.data.impl.FamilyRepositoryImpl
import com.plusmobileapps.chefmate.featureflag.impl.FeatureFlagRepositoryImpl
import com.plusmobileapps.chefmate.grocery.data.impl.FamilyGroceryListRepositoryImpl
import com.plusmobileapps.chefmate.recipebook.data.impl.FamilyRecipeBookRepositoryImpl
import com.plusmobileapps.chefmate.releasenotes.impl.SupabaseReleaseNotesRepository
import com.plusmobileapps.chefmate.subscription.impl.RevenueCatSubscriptionRepository
import com.russhwolf.settings.NSUserDefaultsSettings
import com.russhwolf.settings.Settings
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import platform.Foundation.NSBundle
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIApplication

/**
 * The app graph behind screenshot mode (`-screenshotMode`, debug builds only — see
 * [com.plusmobileapps.chefmate.RootBlocProvider]). It is the production graph with everything that
 * would make a screenshot run non-deterministic swapped out for [ScreenshotBindings] (shared with
 * Android's screenshot graph), plus:
 * - an in-memory database, so every launch starts empty and [ScreenshotSeeder] fills it
 * - its own `NSUserDefaults` suite, so the run never reads or wipes the developer's real settings
 */
@SingleIn(AppScope::class)
@DependencyGraph(
    scope = AppScope::class,
    bindingContainers = [ScreenshotBindings::class],
    excludes =
        [
            DatabaseComponent::class,
            SettingsComponent::class,
            SupabaseModule::class,
            SupabaseAuthenticationRepository::class,
            FamilyRepositoryImpl::class,
            FamilyRecipeBookRepositoryImpl::class,
            FamilyGroceryListRepositoryImpl::class,
            FeatureFlagRepositoryImpl::class,
            RevenueCatSubscriptionRepository::class,
            SupabaseReleaseNotesRepository::class,
        ],
)
abstract class IosScreenshotApplicationComponent : IosAppGraph, ScreenshotGraph {

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(@Provides application: UIApplication): IosScreenshotApplicationComponent
    }

    @Provides @SingleIn(AppScope::class) fun database(): Database = createTestDatabase()

    @Provides
    @SingleIn(AppScope::class)
    fun provideSettings(): Settings {
        val defaults = NSUserDefaults(suiteName = SETTINGS_SUITE)
        return NSUserDefaultsSettings(defaults).apply { clear() }
    }

    /** Fills the graph with the screenshot content. `-screenshotGridView YES` shows the grid. */
    suspend fun seed() {
        ScreenshotSeeder.seed(
            graph = this,
            photoUrl = ::bundledPhotoUrl,
            gridView = NSUserDefaults.standardUserDefaults.boolForKey("screenshotGridView"),
        )
    }
}

/**
 * A bundled recipe photo as a `file://` URL that AsyncImage and Coil load like any other. The
 * photos live in `iosApp/iosApp/ScreenshotFixtures` and ship in Debug builds only.
 */
private fun bundledPhotoUrl(name: String): String? =
    NSBundle.mainBundle
        .URLForResource("screenshot_fixture_$name", withExtension = "jpg")
        ?.absoluteString

private const val SETTINGS_SUITE = "com.plusmobileapps.chefmate.screenshots"
