package com.plusmobileapps.chefmate.admin

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Reads any user's recipes for the admin dashboard (`admin_list_recipes` / `admin_get_recipe`, see
 * `20261217000000_admin_recipes.sql`). Admin-only server-side.
 */
interface RecipesAdminRepository {
    /**
     * A page of recipes, most recently updated first. [search] matches the owner's email or the
     * title (substring, case-insensitive), or the exact owner uid / recipe id; blank lists all.
     * [filters] narrow it further.
     */
    suspend fun list(
        search: String,
        filters: RecipeFilters,
        limit: Int,
        offset: Int,
    ): AdminRecipePage

    /** One recipe in full with its owner, or `null` if it no longer exists. */
    suspend fun get(recipeId: String): AdminRecipeDetail?
}

class SupabaseRecipesAdminRepository(private val client: SupabaseClient) : RecipesAdminRepository {
    override suspend fun list(
        search: String,
        filters: RecipeFilters,
        limit: Int,
        offset: Int,
    ): AdminRecipePage {
        val recipes =
            client.postgrest
                .rpc(
                    "admin_list_recipes",
                    buildJsonObject {
                        search.trim().takeIf { it.isNotEmpty() }?.let { put("search", it) }
                        filters.public?.let { put("public_filter", it) }
                        filters.photo?.let { put("photo_filter", it) }
                        put("favorites_only", filters.favoritesOnly)
                        put("owner_premium_only", filters.ownerPremiumOnly)
                        put("page_size", limit)
                        put("page_offset", offset)
                    },
                )
                .decodeList<AdminRecipe>()
        return AdminRecipePage.of(recipes)
    }

    override suspend fun get(recipeId: String): AdminRecipeDetail? =
        client.postgrest
            .rpc("admin_get_recipe", buildJsonObject { put("p_recipe_id", recipeId) })
            .decodeList<AdminRecipeDetail>()
            .firstOrNull()
}
