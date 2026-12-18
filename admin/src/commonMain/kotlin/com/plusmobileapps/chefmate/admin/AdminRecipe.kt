package com.plusmobileapps.chefmate.admin

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A recipe row as `admin_list_recipes()` returns it: summary fields plus the owner's email. */
@Serializable
data class AdminRecipe(
    val id: String,
    val title: String,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("is_public") val isPublic: Boolean = false,
    @SerialName("is_favorite") val isFavorite: Boolean = false,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("owner_id") val ownerId: String,
    @SerialName("owner_email") val ownerEmail: String? = null,
    @SerialName("owner_avatar_url") val ownerAvatarUrl: String? = null,
    /** Every recipe matching the search, not just this page. Repeated on each row. */
    @SerialName("total_count") val totalCount: Long = 0,
) {
    /** The owner's email, or their bare uid when they have none (anonymous / deleted). */
    val ownerLabel: String
        get() = ownerEmail?.takeIf { it.isNotBlank() } ?: ownerId
}

/**
 * Narrows `admin_list_recipes`. `null` tri-states mean "either"; the toggles are off by default, so
 * [None] lists every recipe.
 */
data class RecipeFilters(
    /** `true` public only, `false` private only. */
    val public: Boolean? = null,
    /** `true` with a photo only, `false` without. */
    val photo: Boolean? = null,
    val favoritesOnly: Boolean = false,
    /** Owners with an active admin premium grant (store subscriptions aren't visible). */
    val ownerPremiumOnly: Boolean = false,
) {
    /** How many filters are narrowing the list, for the "Clear filters (n)" action. */
    val activeCount: Int
        get() = listOf(public != null, photo != null, favoritesOnly, ownerPremiumOnly).count { it }

    /** Tapping a tri-state chip that's already selected clears it; otherwise selects it. */
    fun togglePublic(value: Boolean): RecipeFilters =
        copy(public = if (public == value) null else value)

    fun togglePhoto(value: Boolean): RecipeFilters =
        copy(photo = if (photo == value) null else value)

    companion object {
        val None = RecipeFilters()
    }
}

/** One page of [AdminRecipe]s plus the total number matching the search. */
data class AdminRecipePage(val recipes: List<AdminRecipe>, val total: Long) {
    /** Whether rows beyond [loaded] remain to be fetched. */
    fun hasMore(loaded: Int): Boolean = loaded < total

    companion object {
        fun of(recipes: List<AdminRecipe>): AdminRecipePage =
            AdminRecipePage(recipes, recipes.firstOrNull()?.totalCount ?: 0)
    }
}

/** One recipe in full as `admin_get_recipe()` returns it, with its owner's account info. */
@Serializable
data class AdminRecipeDetail(
    val id: String,
    val title: String,
    val description: String? = null,
    val ingredients: String? = null,
    val directions: String? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("source_url") val sourceUrl: String? = null,
    val servings: Int? = null,
    @SerialName("prep_time") val prepTime: Int? = null,
    @SerialName("cook_time") val cookTime: Int? = null,
    @SerialName("total_time") val totalTime: Int? = null,
    val calories: Int? = null,
    @SerialName("star_rating") val starRating: Int? = null,
    @SerialName("is_favorite") val isFavorite: Boolean = false,
    @SerialName("is_public") val isPublic: Boolean = false,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("owner_id") val ownerId: String,
    @SerialName("owner_email") val ownerEmail: String? = null,
    @SerialName("owner_name") val ownerName: String? = null,
    @SerialName("owner_avatar_url") val ownerAvatarUrl: String? = null,
    @SerialName("owner_is_anonymous") val ownerIsAnonymous: Boolean = false,
    /** `null` when the owner's auth account no longer exists. */
    @SerialName("owner_created_at") val ownerCreatedAt: String? = null,
    @SerialName("owner_last_sign_in_at") val ownerLastSignInAt: String? = null,
    @SerialName("owner_premium_active") val ownerPremiumActive: Boolean = false,
    @SerialName("owner_premium_expires_at") val ownerPremiumExpiresAt: String? = null,
    @SerialName("owner_recipe_count") val ownerRecipeCount: Long = 0,
) {
    val ownerLabel: String
        get() = ownerEmail?.takeIf { it.isNotBlank() } ?: ownerId

    val ownerHasEmail: Boolean
        get() = !ownerEmail.isNullOrBlank()

    /** Whether the owner's auth account is gone (the join found no user). */
    val ownerMissing: Boolean
        get() = ownerCreatedAt == null

    /** The premium pill text, or `null` when the owner has no active grant. */
    val ownerPremiumLabel: String?
        get() =
            when {
                !ownerPremiumActive -> null
                ownerPremiumExpiresAt == null -> "Premium"
                else -> "Premium until ${ownerPremiumExpiresAt.take(10)}"
            }

    /** Ingredient lines, one per line of the stored text, blanks dropped. */
    val ingredientLines: List<String>
        get() = ingredients.toLines()

    /** Direction steps, one per line of the stored text, blanks dropped. */
    val directionLines: List<String>
        get() = directions.toLines()

    /** Servings / times / calories / rating as short labels, skipping the unset ones. */
    val facts: List<String>
        get() = buildList {
            servings?.let { add("Serves $it") }
            prepTime?.let { add("Prep ${formatMinutes(it)}") }
            cookTime?.let { add("Cook ${formatMinutes(it)}") }
            totalTime?.let { add("Total ${formatMinutes(it)}") }
            calories?.let { add("$it cal") }
            starRating?.takeIf { it > 0 }?.let { add("$it★") }
        }

    companion object {
        /** `90` → `1h 30m`, `45` → `45m`, `120` → `2h`. */
        fun formatMinutes(minutes: Int): String {
            val h = minutes / 60
            val m = minutes % 60
            return when {
                h == 0 -> "${m}m"
                m == 0 -> "${h}h"
                else -> "${h}h ${m}m"
            }
        }

        private fun String?.toLines(): List<String> =
            orEmpty().lines().map { it.trim() }.filter { it.isNotEmpty() }
    }
}
