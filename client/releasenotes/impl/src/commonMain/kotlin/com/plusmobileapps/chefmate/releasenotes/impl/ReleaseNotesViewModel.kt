package com.plusmobileapps.chefmate.releasenotes.impl

import com.plusmobileapps.chefmate.ViewModel
import com.plusmobileapps.chefmate.di.Main
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotesBloc.Model
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotesBloc.Status
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotesRepository
import dev.zacsweers.metro.Inject
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Inject
class ReleaseNotesViewModel(
    @Main mainContext: CoroutineContext,
    private val repository: ReleaseNotesRepository,
) : ViewModel(mainContext) {

    // The cached newest page shows straight away; the first fetch replaces it.
    private val _state =
        MutableStateFlow(Model(releases = repository.cachedLatest(), status = Status.Loading))
    val state: StateFlow<Model> = _state.asStateFlow()

    /**
     * False until a page has come from the network, so the cached page is replaced, not added to.
     */
    private var hasFetchedFirstPage = false

    init {
        load()
    }

    fun loadMore() {
        val current = _state.value
        if (current.status == Status.Idle && current.hasMore) load()
    }

    fun retry() {
        if (_state.value.status == Status.Error) load()
    }

    private fun load() {
        val isFirstPage = !hasFetchedFirstPage
        val offset = if (isFirstPage) 0 else _state.value.releases.size
        _state.update { it.copy(status = Status.Loading) }
        scope.launch {
            try {
                val page = repository.page(offset = offset, limit = PAGE_SIZE)
                hasFetchedFirstPage = true
                _state.update { current ->
                    current.copy(
                        releases =
                            if (isFirstPage) page
                            else (current.releases + page).distinctBy { it.version },
                        status = Status.Idle,
                        hasMore = page.size == PAGE_SIZE,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(status = Status.Error) }
            }
        }
    }

    internal companion object {
        const val PAGE_SIZE = 10
    }
}
