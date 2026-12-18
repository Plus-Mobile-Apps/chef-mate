package com.plusmobileapps.chefmate.screenshot

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.plusmobileapps.chefmate.auth.data.impl.SupabaseAuthenticationRepository
import com.plusmobileapps.chefmate.auth.data.impl.SupabaseModule
import com.plusmobileapps.chefmate.client.database.di.DatabaseComponent
import com.plusmobileapps.chefmate.database.Database
import com.plusmobileapps.chefmate.di.AndroidAppGraph
import com.plusmobileapps.chefmate.di.AppScope
import com.plusmobileapps.chefmate.di.SettingsComponent
import com.plusmobileapps.chefmate.family.data.impl.FamilyRepositoryImpl
import com.plusmobileapps.chefmate.featureflag.impl.FeatureFlagRepositoryImpl
import com.plusmobileapps.chefmate.grocery.data.impl.FamilyGroceryListRepositoryImpl
import com.plusmobileapps.chefmate.recipebook.data.impl.FamilyRecipeBookRepositoryImpl
import com.plusmobileapps.chefmate.releasenotes.impl.SupabaseReleaseNotesRepository
import com.plusmobileapps.chefmate.subscription.impl.RevenueCatSubscriptionRepository
import com.russhwolf.settings.Settings
import com.russhwolf.settings.SharedPreferencesSettings
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

/**
 * The app graph behind screenshot mode (debug builds only — see [ScreenshotMode]). The Android twin
 * of `IosScreenshotApplicationComponent`: the production graph with everything that would make a
 * screenshot run non-deterministic swapped out for [ScreenshotBindings], plus:
 * - an in-memory database, so every launch starts empty and [ScreenshotSeeder] fills it
 * - its own SharedPreferences file, so the run never reads or wipes the developer's real settings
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
abstract class AndroidScreenshotApplicationComponent : AndroidAppGraph, ScreenshotGraph {

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(@Provides context: Context): AndroidScreenshotApplicationComponent
    }

    @Provides
    @SingleIn(AppScope::class)
    fun database(context: Context): Database =
        Database(
            AndroidSqliteDriver(
                schema = Database.Schema,
                context = context,
                // No name: an in-memory database, empty on every launch.
                name = null,
                callback =
                    object : AndroidSqliteDriver.Callback(Database.Schema) {
                        override fun onConfigure(db: SupportSQLiteDatabase) {
                            super.onConfigure(db)
                            db.setForeignKeyConstraintsEnabled(true)
                        }
                    },
            ),
        )

    @Provides
    @SingleIn(AppScope::class)
    fun provideSettings(context: Context): Settings =
        SharedPreferencesSettings(
                context.getSharedPreferences(SETTINGS_FILE, Context.MODE_PRIVATE),
            )
            .apply { clear() }
}

private const val SETTINGS_FILE = "com.plusmobileapps.chefmate.screenshots"
