package com.plusmobileapps.chefmate.releasenotes.testing

import com.plusmobileapps.chefmate.releasenotes.ReleaseNotes
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotesRepository

/**
 * In-memory [ReleaseNotesRepository]. [releases] is the published history, newest first. Set
 * [failure] to make every fetch throw it (e.g. to simulate being offline).
 */
class FakeReleaseNotesRepository(
    var releases: List<ReleaseNotes> = emptyList(),
    var cached: List<ReleaseNotes> = emptyList(),
) : ReleaseNotesRepository {

    var failure: Exception? = null

    /** The `(offset, limit)` of every [page] call, in order. */
    val pageRequests = mutableListOf<Pair<Int, Int>>()

    var forVersionCalls = 0
        private set

    override suspend fun forVersion(version: String): ReleaseNotes? {
        forVersionCalls++
        failure?.let { throw it }
        return releases.firstOrNull { it.version == version }
    }

    override suspend fun page(offset: Int, limit: Int): List<ReleaseNotes> {
        pageRequests += offset to limit
        failure?.let { throw it }
        return releases.drop(offset).take(limit)
    }

    override fun cachedLatest(): List<ReleaseNotes> = cached
}
