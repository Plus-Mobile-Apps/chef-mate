package com.plusmobileapps.chefmate.admin

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Admin-issued ChefMate Premium grants (`premium_grants`, see `20261212_add_premium_grants.sql`).
 * Every call is gated server-side: the table's write policies and both RPCs require `is_admin()`.
 */
interface PremiumGrantsAdminRepository {
    /** Every grant, expired ones included, newest first. */
    suspend fun list(): List<AdminPremiumGrant>

    /** Resolves an email address or user uuid to an existing user id, or `null` if none matches. */
    suspend fun resolveUser(identifier: String): String?

    suspend fun create(userId: String, expiresAt: String?, reason: String?)

    /** Revokes a grant by deleting its row. */
    suspend fun revoke(id: String)
}

class SupabasePremiumGrantsAdminRepository(private val client: SupabaseClient) :
    PremiumGrantsAdminRepository {

    override suspend fun list(): List<AdminPremiumGrant> =
        client.postgrest.rpc("admin_list_premium_grants").decodeList()

    override suspend fun resolveUser(identifier: String): String? {
        val result =
            client.postgrest
                .rpc("admin_resolve_user", buildJsonObject { put("identifier", identifier) })
                .decodeAs<JsonElement>()
        return if (result is JsonNull) null else result.jsonPrimitive.content
    }

    override suspend fun create(userId: String, expiresAt: String?, reason: String?) {
        // `granted_by` is left out so the column default (`auth.uid()`) records the admin.
        client
            .from(TABLE)
            .insert(
                buildJsonObject {
                    put("user_id", userId)
                    put("entitlement", "premium")
                    expiresAt?.let { put("expires_at", it) }
                    reason?.let { put("reason", it) }
                },
            )
    }

    override suspend fun revoke(id: String) {
        client.from(TABLE).delete { filter { eq("id", id) } }
    }

    private companion object {
        const val TABLE = "premium_grants"
    }
}
