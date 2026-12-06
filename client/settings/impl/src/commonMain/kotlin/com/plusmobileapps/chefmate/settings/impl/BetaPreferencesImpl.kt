package com.plusmobileapps.chefmate.settings.impl

import com.plusmobileapps.chefmate.di.AppScope
import com.plusmobileapps.chefmate.settings.BetaPreferences
import com.russhwolf.settings.Settings
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal const val LEGACY_UI_KEY = "settings.use_legacy_ui"

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class BetaPreferencesImpl(private val settings: Settings) : BetaPreferences {

    private val _isLegacyUiEnabled =
        MutableStateFlow(settings.getBoolean(LEGACY_UI_KEY, defaultValue = false))

    override val isLegacyUiEnabled: StateFlow<Boolean> = _isLegacyUiEnabled.asStateFlow()

    override fun setLegacyUiEnabled(enabled: Boolean) {
        settings.putBoolean(LEGACY_UI_KEY, enabled)
        _isLegacyUiEnabled.value = enabled
    }
}
