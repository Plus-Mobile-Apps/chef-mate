package com.plusmobileapps.chefmate.screenshot

import com.plusmobileapps.chefmate.ApplicationComponent
import com.plusmobileapps.chefmate.auth.data.impl.SupabaseAuthenticationRepository
import com.plusmobileapps.chefmate.auth.data.impl.SupabaseModule
import com.plusmobileapps.chefmate.client.database.di.DatabaseComponent
import com.plusmobileapps.chefmate.database.Database
import com.plusmobileapps.chefmate.database.testing.createTestDatabase
import com.plusmobileapps.chefmate.di.AppScope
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

/**
 * Screenshot mode's graph for the native macOS app: the twin of the iOS
 * `IosScreenshotApplicationComponent` (same excludes, same seeded data), without `UIApplication`.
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
abstract class MacScreenshotApplicationComponent : ApplicationComponent, ScreenshotGraph {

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
