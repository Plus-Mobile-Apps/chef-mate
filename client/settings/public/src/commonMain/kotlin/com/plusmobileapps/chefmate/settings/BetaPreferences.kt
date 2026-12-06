package com.plusmobileapps.chefmate.settings

import kotlinx.coroutines.flow.StateFlow

/**
 * Device-local UI preferences the user toggles from Settings → Beta. Stored on this device only.
 */
interface BetaPreferences {
    /**
     * iOS only: launch the legacy Compose UI instead of the native SwiftUI shell (the default).
     * Read once at launch, so a change takes effect on the next cold start.
     */
    val isLegacyUiEnabled: StateFlow<Boolean>

    fun setLegacyUiEnabled(enabled: Boolean)
}
