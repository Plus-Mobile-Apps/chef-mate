package com.plusmobileapps.chefmate.admin

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * CRUD for the `release_notes` table behind the app's "What's new" sheet. Writes are gated
 * server-side by the admin RLS policies in `20261203_add_release_notes.sql`.
 */
interface ReleaseNotesAdminRepository {
    /** Every row, drafts included, newest `released_at` first (the app's history order). */
    suspend fun list(): List<AdminReleaseNotes>

    suspend fun create(notes: AdminReleaseNotes)

    suspend fun update(notes: AdminReleaseNotes)

    suspend fun delete(version: String)
}

class SupabaseReleaseNotesAdminRepository(private val client: SupabaseClient) :
    ReleaseNotesAdminRepository {

    override suspend fun list(): List<AdminReleaseNotes> =
        client
            .from(TABLE)
            .select(COLUMNS) { order(column = "released_at", order = Order.DESCENDING) }
            .decodeList()

    // Insert (not upsert) so reusing a version that already has notes surfaces a conflict error
    // instead of silently overwriting the published notes for that version.
    override suspend fun create(notes: AdminReleaseNotes) {
        client.from(TABLE).insert(notes.toPayload())
    }

    override suspend fun update(notes: AdminReleaseNotes) {
        client.from(TABLE).update(notes.toPayload()) { filter { eq("version", notes.version) } }
    }

    override suspend fun delete(version: String) {
        client.from(TABLE).delete { filter { eq("version", version) } }
    }

    private companion object {
        const val TABLE = "release_notes"
        // Explicit columns so the audit timestamps never reach decoding.
        val COLUMNS = Columns.list("version", "items", "platforms", "published", "released_at")
    }
}

/**
 * Built by hand rather than serialized so a missing [AdminReleaseNotes.releasedAt] is left out
 * (letting the column default to `now()`) instead of being sent as `null` into a NOT NULL column,
 * and so an item without a body is stored as `{"title": …}` exactly like hand-written rows.
 */
internal fun AdminReleaseNotes.toPayload(): JsonObject = buildJsonObject {
    put("version", version)
    putJsonArray("items") {
        items.forEach { item ->
            addJsonObject {
                put("title", item.title)
                item.body?.let { put("body", it) }
            }
        }
    }
    put("platforms", platforms?.let { list -> JsonArray(list.map(::JsonPrimitive)) } ?: JsonNull)
    put("published", published)
    releasedAt?.let { put("released_at", it) }
}
