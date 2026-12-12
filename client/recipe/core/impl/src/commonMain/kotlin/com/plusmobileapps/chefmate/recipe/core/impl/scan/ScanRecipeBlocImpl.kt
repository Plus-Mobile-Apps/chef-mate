package com.plusmobileapps.chefmate.recipe.core.impl.scan

import com.arkivanov.essenty.backhandler.BackCallback
import com.plusmobileapps.chefmate.BlocContext
import com.plusmobileapps.chefmate.Consumer
import com.plusmobileapps.chefmate.di.AppScope
import com.plusmobileapps.chefmate.getViewModel
import com.plusmobileapps.chefmate.recipe.core.scan.ScanRecipeBloc
import com.plusmobileapps.chefmate.util.PickedImage
import com.plusmobileapps.metro.extensions.assistedfactory.ContributesAssistedFactory
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedInject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

@AssistedInject
@ContributesAssistedFactory(
    scope = AppScope::class,
    assistedFactory = ScanRecipeBloc.Factory::class,
)
class ScanRecipeBlocImpl(
    @Assisted context: BlocContext,
    @Assisted private val output: Consumer<ScanRecipeBloc.Output>,
    private val viewModelFactory: () -> ScanRecipeViewModel,
) : ScanRecipeBloc, BlocContext by context {

    private val scope = createScope()

    private val viewModel: ScanRecipeViewModel = instanceKeeper.getViewModel { viewModelFactory() }

    // Intercepts system/predictive back once photos exist so they aren't silently thrown away.
    private val discardBackCallback = BackCallback(isEnabled = false) { viewModel.requestBack() }

    override val state: StateFlow<ScanRecipeBloc.Model> = viewModel.state

    init {
        backHandler.register(discardBackCallback)
        viewModel.state
            .onEach { discardBackCallback.isEnabled = it.photos.isNotEmpty() }
            .launchIn(scope)
        scope.launch {
            viewModel.output.collect {
                when (it) {
                    is ScanRecipeViewModel.Output.Extracted ->
                        output.onNext(
                            ScanRecipeBloc.Output.Extracted(
                                recipe = it.recipe,
                                hasCoverPhoto = it.hasCoverPhoto,
                            ),
                        )
                    ScanRecipeViewModel.Output.Cancelled ->
                        output.onNext(ScanRecipeBloc.Output.Cancelled)
                }
            }
        }
    }

    override fun onBackClicked() = viewModel.requestBack()

    override fun onPhotosAdded(photos: List<PickedImage>) = viewModel.addPhotos(photos)

    override fun onPhotoSelected(photoId: Long) = viewModel.selectPhoto(photoId)

    override fun onRemovePhotoClicked(photoId: Long) = viewModel.removePhoto(photoId)

    override fun onCoverPhotoCropped(photoId: Long, croppedBytes: ByteArray) =
        viewModel.setCoverPhoto(photoId, croppedBytes)

    override fun onClearCoverPhotoClicked() = viewModel.clearCoverPhoto()

    override fun onExtractClicked() = viewModel.extract()

    override fun onErrorDismissed() = viewModel.dismissError()

    override fun onDiscardConfirmed() = viewModel.confirmDiscard()

    override fun onDiscardCancelled() = viewModel.cancelDiscard()
}
