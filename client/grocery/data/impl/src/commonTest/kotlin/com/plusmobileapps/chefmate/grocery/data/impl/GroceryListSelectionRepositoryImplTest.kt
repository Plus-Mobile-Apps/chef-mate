@file:Suppress("FunctionName")

package com.plusmobileapps.chefmate.grocery.data.impl

import com.russhwolf.settings.MapSettings
import io.kotest.matchers.shouldBe
import kotlin.test.Test

class GroceryListSelectionRepositoryImplTest {

    private val settings = MapSettings()

    @Test
    fun nothing_is_selected_before_the_user_picks_a_list() {
        GroceryListSelectionRepositoryImpl(settings).lastSelectedListId shouldBe null
    }

    @Test
    fun remembers_the_selected_list_across_launches() {
        GroceryListSelectionRepositoryImpl(settings).select(42L)

        GroceryListSelectionRepositoryImpl(settings).lastSelectedListId shouldBe 42L
    }

    @Test
    fun clearing_forgets_the_selected_list() {
        val repo = GroceryListSelectionRepositoryImpl(settings)
        repo.select(42L)

        repo.clear()

        GroceryListSelectionRepositoryImpl(settings).lastSelectedListId shouldBe null
    }

    @Test
    fun selecting_a_list_updates_observers_immediately() {
        val repo = GroceryListSelectionRepositoryImpl(settings)

        repo.select(7L)

        repo.selectedListId.value shouldBe 7L
    }

    @Test
    fun adopts_the_add_to_grocery_sheets_old_pick_when_nothing_else_was_stored() {
        settings.putLong("last_grocery_list_id", 5L)

        GroceryListSelectionRepositoryImpl(settings).lastSelectedListId shouldBe 5L
        settings.hasKey("last_grocery_list_id") shouldBe false
        GroceryListSelectionRepositoryImpl(settings).lastSelectedListId shouldBe 5L
    }

    @Test
    fun the_grocery_tabs_pick_wins_over_the_old_add_sheet_pick() {
        settings.putLong("grocery_selected_list_id", 3L)
        settings.putLong("last_grocery_list_id", 5L)

        GroceryListSelectionRepositoryImpl(settings).lastSelectedListId shouldBe 3L
        settings.hasKey("last_grocery_list_id") shouldBe false
    }
}
