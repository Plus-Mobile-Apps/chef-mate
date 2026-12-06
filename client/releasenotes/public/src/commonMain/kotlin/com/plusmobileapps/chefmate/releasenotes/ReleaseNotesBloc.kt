package com.plusmobileapps.chefmate.releasenotes

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.plusmobileapps.chefmate.BlocContext
import com.plusmobileapps.chefmate.Consumer
import com.plusmobileapps.chefmate.releasenotes.ui.ReleaseNotesScreen
import com.plusmobileapps.chefmate.ui.ComposeScreen
import kotlinx.coroutines.flow.StateFlow

/**
 * Settings → What's new: every published release's notes, newest first, loaded a page at a time.
 */
interface ReleaseNotesBloc : ComposeScreen {
    val state: StateFlow<Model>

    @Composable
    override fun Content(modifier: Modifier) {
        ReleaseNotesScreen(bloc = this, modifier = modifier)
    }

    fun onBack()

    /** The end of the list scrolled into view. Ignored while a page is loading or none remain. */
    fun onLoadMore()

    /** Retry the page that failed to load. */
    fun onRetry()

    data class Model(
        val releases: List<ReleaseNotes> = emptyList(),
        val status: Status = Status.Loading,
        /** True while more pages may exist past [releases]. */
        val hasMore: Boolean = false,
    )

    enum class Status {
        /** A page is being fetched. */
        Loading,
        Idle,
        /** The last fetch failed; [onRetry] repeats it. */
        Error,
    }

    sealed class Output {
        data object Back : Output()
    }

    fun interface Factory {
        fun create(context: BlocContext, output: Consumer<Output>): ReleaseNotesBloc
    }
}
