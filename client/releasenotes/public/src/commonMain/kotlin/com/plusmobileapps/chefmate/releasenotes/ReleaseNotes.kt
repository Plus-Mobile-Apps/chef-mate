package com.plusmobileapps.chefmate.releasenotes

/** The What's New content published for one app [version]. */
data class ReleaseNotes(val version: String, val items: List<ReleaseNoteItem>)

/** One highlight in a release: a short [title] and an optional longer [body]. */
data class ReleaseNoteItem(val title: String, val body: String? = null)

/**
 * Published release notes, filtered to this platform. Backed by the Supabase `release_notes` table
 * (see docs/release-notes.md), so notes can be written or corrected without shipping a build.
 */
interface ReleaseNotesRepository {
    /** The notes for [version], or null when none are published for it. Throws on failure. */
    suspend fun forVersion(version: String): ReleaseNotes?

    /**
     * One page of published notes, newest release first, starting at [offset]. A page shorter than
     * [limit] is the last one. Throws on failure.
     */
    suspend fun page(offset: Int, limit: Int): List<ReleaseNotes>

    /** The newest page as last fetched, shown before (or instead of, when offline) a refresh. */
    fun cachedLatest(): List<ReleaseNotes>
}
