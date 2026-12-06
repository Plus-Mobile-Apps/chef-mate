package com.plusmobileapps.chefmate.admin

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A `release_notes` row as the admin tool sees it, drafts included. Mirrors the columns the app's
 * `SupabaseReleaseNotesRepository` reads (client/releasenotes), plus `published`, which the app
 * never sees because RLS hides drafts from it.
 */
@Serializable
data class AdminReleaseNotes(
    /** The app's versionName exactly (e.g. `1.10.6`). Primary key. */
    val version: String,
    val items: List<AdminReleaseNoteItem> = emptyList(),
    /** `null` means every platform; otherwise a subset of `android`, `ios`, `jvm`. */
    val platforms: List<String>? = null,
    val published: Boolean = false,
    /**
     * Sort key for the in-app history, as Postgres returns it (ISO-8601). `null` only on a new row
     * that hasn't been saved yet, where the database fills in `now()`.
     */
    @SerialName("released_at") val releasedAt: String? = null,
)

/** One highlight. Same shape as the app's `ReleaseNoteItem`: `title` required, `body` optional. */
@Serializable data class AdminReleaseNoteItem(val title: String, val body: String? = null)
