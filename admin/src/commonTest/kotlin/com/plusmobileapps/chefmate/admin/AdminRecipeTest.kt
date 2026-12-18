package com.plusmobileapps.chefmate.admin

import io.kotest.matchers.shouldBe
import kotlin.test.Test

class AdminRecipeTest {

    private fun row(id: String = "r1", ownerEmail: String? = "cook@example.com", total: Long = 0) =
        AdminRecipe(
            id = id,
            title = "Soup",
            createdAt = "2026-12-01T00:00:00Z",
            updatedAt = "2026-12-02T00:00:00Z",
            ownerId = "u1",
            ownerEmail = ownerEmail,
            totalCount = total,
        )

    private fun detail(
        ingredients: String? = null,
        directions: String? = null,
        ownerEmail: String? = "cook@example.com",
        ownerCreatedAt: String? = "2026-11-01T00:00:00Z",
        premiumActive: Boolean = false,
        premiumExpiresAt: String? = null,
    ) =
        AdminRecipeDetail(
            id = "r1",
            title = "Soup",
            ingredients = ingredients,
            directions = directions,
            createdAt = "2026-12-01T00:00:00Z",
            updatedAt = "2026-12-02T00:00:00Z",
            ownerId = "u1",
            ownerEmail = ownerEmail,
            ownerCreatedAt = ownerCreatedAt,
            ownerPremiumActive = premiumActive,
            ownerPremiumExpiresAt = premiumExpiresAt,
        )

    @Test
    fun owner_label_falls_back_to_uid() {
        row().ownerLabel shouldBe "cook@example.com"
        row(ownerEmail = null).ownerLabel shouldBe "u1"
        row(ownerEmail = " ").ownerLabel shouldBe "u1"
        detail(ownerEmail = null).ownerLabel shouldBe "u1"
    }

    @Test
    fun page_total_comes_from_rows_and_drives_has_more() {
        val page = AdminRecipePage.of(listOf(row(id = "a", total = 3), row(id = "b", total = 3)))
        page.total shouldBe 3
        page.hasMore(loaded = 2) shouldBe true
        page.hasMore(loaded = 3) shouldBe false
        AdminRecipePage.of(emptyList()).hasMore(loaded = 0) shouldBe false
    }

    @Test
    fun lines_split_on_newlines_and_drop_blanks() {
        val recipe = detail(ingredients = "1 cup rice\n\n  2 eggs \r\n", directions = null)
        recipe.ingredientLines shouldBe listOf("1 cup rice", "2 eggs")
        recipe.directionLines shouldBe emptyList()
    }

    @Test
    fun owner_missing_when_no_account() {
        detail().ownerMissing shouldBe false
        detail(ownerCreatedAt = null).ownerMissing shouldBe true
    }

    @Test
    fun owner_premium_label_reflects_grant() {
        detail().ownerPremiumLabel shouldBe null
        detail(premiumActive = true).ownerPremiumLabel shouldBe "Premium"
        detail(premiumActive = true, premiumExpiresAt = "2027-01-31T23:59:59+00:00")
            .ownerPremiumLabel shouldBe "Premium until 2027-01-31"
    }

    @Test
    fun facts_skip_unset_values_and_format_minutes() {
        detail().facts shouldBe emptyList()
        detail()
            .copy(servings = 4, prepTime = 15, cookTime = 90, totalTime = 120, calories = 350)
            .facts shouldBe listOf("Serves 4", "Prep 15m", "Cook 1h 30m", "Total 2h", "350 cal")
    }

    @Test
    fun filters_count_only_active_ones() {
        RecipeFilters.None.activeCount shouldBe 0
        RecipeFilters(public = false, photo = true, favoritesOnly = true, ownerPremiumOnly = true)
            .activeCount shouldBe 4
    }

    @Test
    fun tri_state_filters_toggle_off_when_reselected() {
        val publicOnly = RecipeFilters.None.togglePublic(true)
        publicOnly.public shouldBe true
        publicOnly.togglePublic(false).public shouldBe false
        publicOnly.togglePublic(true).public shouldBe null
        RecipeFilters.None.togglePhoto(false).togglePhoto(false).photo shouldBe null
    }

    @Test
    fun avatar_initial_uses_first_letter_or_digit() {
        avatarInitial("cook@example.com") shouldBe "C"
        avatarInitial("  _9lives") shouldBe "9"
        avatarInitial("") shouldBe "?"
    }
}
