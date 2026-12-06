package com.plusmobileapps.chefmate.grocery.data.impl

import com.plusmobileapps.chefmate.di.AppScope
import com.plusmobileapps.chefmate.grocery.data.GroceryListSelectionRepository
import com.russhwolf.settings.Settings
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * App-scoped so every screen observes the same [selectedListId] and sees a pick made elsewhere
 * immediately.
 */
@SingleIn(AppScope::class)
@Inject
@ContributesBinding(AppScope::class)
class GroceryListSelectionRepositoryImpl(private val settings: Settings) :
    GroceryListSelectionRepository {

    private val _selectedListId = MutableStateFlow(loadInitial())

    override val selectedListId: StateFlow<Long?> = _selectedListId.asStateFlow()

    override fun select(listId: Long) {
        settings.putLong(KEY_SELECTED_LIST_ID, listId)
        _selectedListId.value = listId
    }

    override fun clear() {
        settings.remove(KEY_SELECTED_LIST_ID)
        _selectedListId.value = null
    }

    /**
     * The add-to-grocery-list sheet used to remember its own pick under [LEGACY_KEY_ADD_SHEET], so
     * the two screens could disagree. Adopt that value once when the grocery tab never stored one,
     * then drop the old key so there's only one place left.
     */
    private fun loadInitial(): Long? {
        val legacy = settings.getLongOrNull(LEGACY_KEY_ADD_SHEET)
        if (legacy != null) settings.remove(LEGACY_KEY_ADD_SHEET)
        val current = settings.getLongOrNull(KEY_SELECTED_LIST_ID)
        if (current == null && legacy != null) {
            settings.putLong(KEY_SELECTED_LIST_ID, legacy)
            return legacy
        }
        return current
    }

    private companion object {
        const val KEY_SELECTED_LIST_ID = "grocery_selected_list_id"
        const val LEGACY_KEY_ADD_SHEET = "last_grocery_list_id"
    }
}
