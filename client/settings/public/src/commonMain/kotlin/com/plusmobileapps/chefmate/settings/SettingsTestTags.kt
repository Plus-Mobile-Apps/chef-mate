package com.plusmobileapps.chefmate.settings

object SettingsTestTags {
    const val SCREEN = "SettingsScreen"

    /** App settings row that opens the browser bookmarks manager. */
    const val BROWSER_BOOKMARKS = "SettingsBrowserBookmarks"

    /** More-tab row that opens Manage Family. Only present while the flag is on. */
    const val MANAGE_FAMILY_ROW = "SettingsManageFamilyRow"

    /** App settings "Use legacy UI" toggle (iOS Compose UI opt-out). Only present on iOS. */
    const val LEGACY_UI_TOGGLE = "SettingsLegacyUiToggle"
}
