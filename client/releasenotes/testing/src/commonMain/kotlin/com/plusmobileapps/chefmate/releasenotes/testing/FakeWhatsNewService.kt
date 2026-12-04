package com.plusmobileapps.chefmate.releasenotes.testing

import com.plusmobileapps.chefmate.releasenotes.ReleaseNotes
import com.plusmobileapps.chefmate.releasenotes.WhatsNewService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** [WhatsNewService] that shows [notesOnCheck] (if any) when [checkForNewRelease] is called. */
class FakeWhatsNewService(var notesOnCheck: ReleaseNotes? = null) : WhatsNewService {

    private val _pending = MutableStateFlow<ReleaseNotes?>(null)
    override val pending: StateFlow<ReleaseNotes?> = _pending

    var checkCount = 0
        private set

    override suspend fun checkForNewRelease() {
        checkCount++
        notesOnCheck?.let { _pending.value = it }
    }

    override fun onDismissed() {
        _pending.value = null
    }
}
