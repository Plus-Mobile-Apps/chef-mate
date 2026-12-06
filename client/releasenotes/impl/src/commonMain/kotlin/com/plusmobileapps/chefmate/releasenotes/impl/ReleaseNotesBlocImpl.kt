package com.plusmobileapps.chefmate.releasenotes.impl

import com.plusmobileapps.chefmate.BlocContext
import com.plusmobileapps.chefmate.Consumer
import com.plusmobileapps.chefmate.di.AppScope
import com.plusmobileapps.chefmate.getViewModel
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotesBloc
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotesBloc.Model
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotesBloc.Output
import com.plusmobileapps.metro.extensions.assistedfactory.ContributesAssistedFactory
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedInject
import kotlinx.coroutines.flow.StateFlow

@AssistedInject
@ContributesAssistedFactory(
    scope = AppScope::class,
    assistedFactory = ReleaseNotesBloc.Factory::class,
)
class ReleaseNotesBlocImpl(
    @Assisted context: BlocContext,
    @Assisted private val output: Consumer<Output>,
    viewModelFactory: () -> ReleaseNotesViewModel,
) : ReleaseNotesBloc, BlocContext by context {

    private val viewModel = instanceKeeper.getViewModel { viewModelFactory() }

    override val state: StateFlow<Model> = viewModel.state

    override fun onBack() {
        output.onNext(Output.Back)
    }

    override fun onLoadMore() {
        viewModel.loadMore()
    }

    override fun onRetry() {
        viewModel.retry()
    }
}
