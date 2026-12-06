package com.plusmobileapps.chefmate.grocery.data.testing

import com.plusmobileapps.chefmate.grocery.data.GroceryListSelectionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class FakeGroceryListSelectionRepository(lastSelectedListId: Long? = null) :
    GroceryListSelectionRepository {

    private val _selectedListId = MutableStateFlow(lastSelectedListId)

    override val selectedListId: StateFlow<Long?> = _selectedListId

    override fun select(listId: Long) {
        _selectedListId.value = listId
    }

    override fun clear() {
        _selectedListId.value = null
    }
}
