package com.plusmobileapps.chefmate.releasenotes.impl

import com.plusmobileapps.chefmate.Platform
import com.plusmobileapps.chefmate.currentPlatform
import com.plusmobileapps.chefmate.di.AppScope
import com.plusmobileapps.chefmate.releasenotes.ReleaseNoteItem
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotes
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotesRepository
import com.russhwolf.settings.Settings
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.query.filter.PostgrestFilterBuilder
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Reads the Supabase `release_notes` table. Row-level security only exposes published rows, so
 * drafts never reach clients. A row with no `platforms` applies everywhere; otherwise it is shown
 * only on the listed platforms.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SupabaseReleaseNotesRepository
internal constructor(
    private val client: SupabaseClient,
    private val settings: Settings,
    private val platform: Platform,
) : ReleaseNotesRepository {

    @Inject
    constructor(
        client: SupabaseClient,
        settings: Settings,
    ) : this(client, settings, currentPlatform)

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun forVersion(version: String): ReleaseNotes? =
        client
            .from(TABLE)
            .select(COLUMNS) {
                filter {
                    eq("version", version)
                    forThisPlatform()
                }
                limit(1)
            }
            .decodeList<ReleaseNotesRow>()
            .firstOrNull()
            ?.toModel()

    override suspend fun page(offset: Int, limit: Int): List<ReleaseNotes> {
        val rows =
            client
                .from(TABLE)
                .select(COLUMNS) {
                    filter { forThisPlatform() }
                    order("released_at", Order.DESCENDING)
                    range(offset.toLong(), (offset + limit - 1).toLong())
                }
                .decodeList<ReleaseNotesRow>()
        if (offset == 0) settings.putString(CACHE_KEY, json.encodeToString(rows))
        return rows.map { it.toModel() }
    }

    override fun cachedLatest(): List<ReleaseNotes> {
        val raw = settings.getStringOrNull(CACHE_KEY) ?: return emptyList()
        return runCatching { json.decodeFromString<List<ReleaseNotesRow>>(raw) }
            .getOrDefault(emptyList())
            .map { it.toModel() }
    }

    private fun PostgrestFilterBuilder.forThisPlatform() {
        or {
            exact("platforms", null)
            contains("platforms", listOf(platform.name.lowercase()))
        }
    }

    private companion object {
        const val TABLE = "release_notes"
        val COLUMNS = Columns.list("version", "items")
        const val CACHE_KEY = "release_notes.latest.v1"
    }
}

@Serializable
internal data class ReleaseNotesRow(
    val version: String,
    val items: List<ReleaseNoteItemRow> = emptyList(),
)

@Serializable internal data class ReleaseNoteItemRow(val title: String, val body: String? = null)

internal fun ReleaseNotesRow.toModel(): ReleaseNotes =
    ReleaseNotes(
        version = version,
        items =
            items
                .filter { it.title.isNotBlank() }
                .map {
                    ReleaseNoteItem(
                        title = it.title.trim(),
                        body = it.body?.trim()?.ifBlank { null },
                    )
                },
    )
