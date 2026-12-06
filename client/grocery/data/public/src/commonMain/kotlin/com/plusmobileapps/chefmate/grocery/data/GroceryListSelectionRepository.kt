package com.plusmobileapps.chefmate.grocery.data

import kotlinx.coroutines.flow.StateFlow

/**
 * The single source of truth for which grocery list is "current". The grocery tab, the
 * add-to-grocery-list sheet and anywhere else that targets a list all read and write it here, so
 * picking a list in one place is what every other place shows — items never land on a list the user
 * didn't expect. The choice is persisted so it survives relaunches.
 *
 * Resolve the stored id against the lists that actually exist with [resolveSelectedGroceryList] so
 * every screen falls back the same way when the stored list is gone.
 */
interface GroceryListSelectionRepository {
    /** Local id of the list the user picked, or null when they haven't picked one. */
    val selectedListId: StateFlow<Long?>

    /** Snapshot of [selectedListId]. */
    val lastSelectedListId: Long?
        get() = selectedListId.value

    fun select(listId: Long)

    fun clear()
}

/**
 * The list [selectedId] refers to within [lists], falling back to the first list when it's unset or
 * no longer exists. Shared so every screen agrees on which list is current.
 */
fun resolveSelectedGroceryList(
    lists: List<GroceryListModel>,
    selectedId: Long?,
): GroceryListModel? = lists.firstOrNull { it.id == selectedId } ?: lists.firstOrNull()
