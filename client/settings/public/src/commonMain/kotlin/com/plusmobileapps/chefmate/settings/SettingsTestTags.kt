package com.plusmobileapps.chefmate.settings

object SettingsTestTags {
    const val SCREEN = "SettingsScreen"

    /** App settings row that opens the browser bookmarks manager. */
    const val BROWSER_BOOKMARKS = "SettingsBrowserBookmarks"

    /** More-tab row that opens Manage Family. Only present while the flag is on. */
    const val MANAGE_FAMILY_ROW = "SettingsManageFamilyRow"

    /** More-tab row that opens the release-notes history. */
    const val WHATS_NEW_ROW = "SettingsWhatsNewRow"

    /** App settings Beta toggle for the iOS SwiftUI redesign. Only present on iOS. */
    const val SWIFTUI_REDESIGN_TOGGLE = "SettingsSwiftUiRedesignToggle"
}
