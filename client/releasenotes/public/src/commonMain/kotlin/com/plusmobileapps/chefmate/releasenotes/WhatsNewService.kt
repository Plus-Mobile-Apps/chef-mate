package com.plusmobileapps.chefmate.releasenotes

import kotlinx.coroutines.flow.StateFlow

/**
 * App-scoped gate for the What's New sheet shown on the first launch of a release. The root BLoC
 * calls [checkForNewRelease] once per launch; when the running version has published notes that
 * this install hasn't shown yet, the service raises [pending], which a single host at the app root
 * (Compose `WhatsNewHost`, or the SwiftUI shell's global hosts) presents as a sheet.
 *
 * A release's notes are shown at most once per install: the version is recorded as seen as soon as
 * the sheet is raised, so killing the app mid-sheet doesn't bring it back. Settings → What's new
 * lists every release for anyone who wants to read them again.
 */
interface WhatsNewService {
    /** The notes to show, or null when no sheet is pending. */
    val pending: StateFlow<ReleaseNotes?>

    /**
     * Raises [pending] if the running version has unseen notes. A fresh install that is still
     * onboarding skips the sheet — there's nothing "new" to a first-time user. Failures (offline)
     * leave the version unseen, so the next launch tries again.
     */
    suspend fun checkForNewRelease()

    /** The sheet was closed — its button, a drag down, or a tap outside. */
    fun onDismissed()

    /**
     * Developer settings: forget that this version's sheet was seen and check again right away,
     * skipping the onboarding rule, so the sheet can be tested on demand. Reports the outcome,
     * including the failure a normal launch check only logs.
     */
    suspend fun resetAndCheck(): WhatsNewCheckResult
}

/** What [WhatsNewService.resetAndCheck] found. */
sealed interface WhatsNewCheckResult {
    /** The running version's notes are now showing. */
    data object Shown : WhatsNewCheckResult

    /** No published notes (or none with items) for [version] on this platform. */
    data class NoNotes(val version: String) : WhatsNewCheckResult

    /** The fetch failed, e.g. offline or the `release_notes` table is missing. */
    data class Failed(val message: String) : WhatsNewCheckResult
}
