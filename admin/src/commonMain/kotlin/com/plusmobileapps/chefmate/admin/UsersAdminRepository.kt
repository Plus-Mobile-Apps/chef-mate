package com.plusmobileapps.chefmate.admin

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Lists auth users for the admin dashboard (`admin_list_users`, see
 * `20261214070000_admin_list_users.sql`). Admin-only server-side.
 */
interface UsersAdminRepository {
    /**
     * A page of users, newest first. [search] matches the email (substring, case-insensitive) or
     * the exact uid; blank lists everyone.
     */
    suspend fun list(search: String, limit: Int, offset: Int): AdminUserPage
}

class SupabaseUsersAdminRepository(private val client: SupabaseClient) : UsersAdminRepository {
    override suspend fun list(search: String, limit: Int, offset: Int): AdminUserPage {
        val users =
            client.postgrest
                .rpc(
                    "admin_list_users",
                    buildJsonObject {
                        search.trim().takeIf { it.isNotEmpty() }?.let { put("search", it) }
                        put("page_size", limit)
                        put("page_offset", offset)
                    },
                )
                .decodeList<AdminUser>()
        return AdminUserPage.of(users)
    }
}
