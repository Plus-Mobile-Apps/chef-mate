@file:Suppress("FunctionName")

package com.plusmobileapps.chefmate.settings.impl

import com.russhwolf.settings.MapSettings
import io.kotest.matchers.shouldBe
import kotlin.test.Test

class BetaPreferencesImplTest {

    @Test
    fun legacyUi_defaults_to_false_so_swiftui_is_the_default() {
        BetaPreferencesImpl(MapSettings()).isLegacyUiEnabled.value shouldBe false
    }

    @Test
    fun legacyUi_reads_existing_value_from_settings() {
        val settings = MapSettings()
        settings.putBoolean(LEGACY_UI_KEY, true)
        BetaPreferencesImpl(settings).isLegacyUiEnabled.value shouldBe true
    }

    @Test
    fun setLegacyUiEnabled_updates_state_flow_and_settings() {
        val settings = MapSettings()
        val preferences = BetaPreferencesImpl(settings)

        preferences.setLegacyUiEnabled(true)

        preferences.isLegacyUiEnabled.value shouldBe true
        settings.getBoolean(LEGACY_UI_KEY, defaultValue = false) shouldBe true
    }
}
