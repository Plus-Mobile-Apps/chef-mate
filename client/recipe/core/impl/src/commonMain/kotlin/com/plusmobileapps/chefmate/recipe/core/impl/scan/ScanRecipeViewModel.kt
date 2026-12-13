package com.plusmobileapps.chefmate.recipe.core.impl.scan

import chefmate.client.recipe.core.impl.generated.resources.Res
import chefmate.client.recipe.core.impl.generated.resources.scan_recipe_failed
import chefmate.client.recipe.core.impl.generated.resources.scan_recipe_no_api_key
import co.touchlab.kermit.Logger
import com.plusmobileapps.chefmate.ViewModel
import com.plusmobileapps.chefmate.di.Main
import com.plusmobileapps.chefmate.recipe.core.scan.ScanRecipeBloc
import com.plusmobileapps.chefmate.recipe.core.scan.ScanRecipeBloc.CoverPhoto
import com.plusmobileapps.chefmate.recipe.core.scan.ScanRecipeBloc.ScanPhoto
import com.plusmobileapps.chefmate.recipe.data.ExtractedRecipeData
import com.plusmobileapps.chefmate.recipe.data.PendingRecipePhotoStore
import com.plusmobileapps.chefmate.recipe.data.RecipeExtractionError
import com.plusmobileapps.chefmate.recipe.data.RecipeExtractionException
import com.plusmobileapps.chefmate.recipe.data.RecipeImageExtractor
import com.plusmobileapps.chefmate.recipe.data.RecipeImageInput
import com.plusmobileapps.chefmate.text.ResourceString
import com.plusmobileapps.chefmate.util.PickedImage
import com.plusmobileapps.chefmate.util.mimeTypeForImageExtension
import dev.zacsweers.metro.Inject
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Inject
class ScanRecipeViewModel(
    @Main mainContext: CoroutineContext,
    private val imageExtractor: RecipeImageExtractor,
    private val pendingPhotoStore: PendingRecipePhotoStore,
) : ViewModel(mainContext) {

    private val _state = MutableStateFlow(ScanRecipeBloc.Model())
    val state: StateFlow<ScanRecipeBloc.Model> = _state.asStateFlow()

    private val _output = Channel<Output>(Channel.BUFFERED)
    val output: Flow<Output> = _output.receiveAsFlow()

    /** Photo ids only need to be unique within this screen; a counter keeps them stable. */
    private var nextPhotoId = 1L

    /** The latest photo's file extension, keyed by id, for the extraction request's mime type. */
    private val extensions = mutableMapOf<Long, String>()

    private var extractJob: Job? = null

    fun addPhotos(photos: List<PickedImage>) {
        if (photos.isEmpty()) return
        _state.update { model ->
            val accepted =
                photos.take(model.remainingPhotoSlots).map { picked ->
                    val id = nextPhotoId++
                    extensions[id] = picked.fileExtension
                    ScanPhoto(id = id, bytes = picked.bytes)
                }
            if (accepted.isEmpty()) return@update model
            model.copy(
                photos = model.photos + accepted,
                // Follow the newest page so each capture is visible as it lands in the carousel.
                selectedPhotoId = accepted.last().id,
            )
        }
    }

    fun selectPhoto(photoId: Long) {
        _state.update { model ->
            if (model.photos.none { it.id == photoId }) model
            else model.copy(selectedPhotoId = photoId)
        }
    }

    fun removePhoto(photoId: Long) {
        extensions.remove(photoId)
        _state.update { model ->
            val index = model.photos.indexOfFirst { it.id == photoId }
            if (index < 0) return@update model
            val remaining = model.photos.filterNot { it.id == photoId }
            val selected =
                if (model.selectedPhotoId == photoId) {
                    // Land on the neighbour that slid into the removed slot, else the new last one.
                    remaining.getOrNull(index)?.id ?: remaining.lastOrNull()?.id
                } else {
                    model.selectedPhotoId
                }
            model.copy(
                photos = remaining,
                selectedPhotoId = selected,
                coverPhoto = model.coverPhoto?.takeUnless { it.sourcePhotoId == photoId },
            )
        }
    }

    fun setCoverPhoto(photoId: Long, croppedBytes: ByteArray) {
        _state.update { model ->
            if (model.photos.none { it.id == photoId }) model
            else model.copy(coverPhoto = CoverPhoto(sourcePhotoId = photoId, bytes = croppedBytes))
        }
    }

    fun clearCoverPhoto() {
        _state.update { it.copy(coverPhoto = null) }
    }

    fun extract() {
        val model = _state.value
        if (!model.canExtract) return
        val images =
            model.photos.map { photo ->
                RecipeImageInput(
                    bytes = photo.bytes,
                    mimeType = mimeTypeForImageExtension(extensions[photo.id] ?: "jpg"),
                )
            }
        val cover = model.coverPhoto
        _state.update { it.copy(isExtracting = true, error = null) }
        extractJob = scope.launch {
            try {
                val recipe = imageExtractor.extractFromImages(images)
                cover?.let { pendingPhotoStore.put(bytes = it.bytes, fileExtension = "jpg") }
                _output.send(Output.Extracted(recipe = recipe, hasCoverPhoto = cover != null))
            } catch (e: CancellationException) {
                throw e
            } catch (e: RecipeExtractionException) {
                Logger.w(e) { "Recipe scan failed: ${e.error}" }
                _state.update {
                    it.copy(
                        error =
                            if (e.error == RecipeExtractionError.MISSING_API_KEY)
                                ResourceString(Res.string.scan_recipe_no_api_key)
                            else ResourceString(Res.string.scan_recipe_failed),
                    )
                }
            } catch (e: Throwable) {
                Logger.w(e) { "Recipe scan failed" }
                _state.update { it.copy(error = ResourceString(Res.string.scan_recipe_failed)) }
            } finally {
                _state.update { it.copy(isExtracting = false) }
            }
        }
    }

    fun dismissError() {
        _state.update { it.copy(error = null) }
    }

    /**
     * Back was pressed. With nothing captured the screen just closes; otherwise the user confirms
     * discarding their photos first (an in-flight extraction is abandoned on confirm).
     */
    fun requestBack() {
        if (_state.value.photos.isEmpty()) {
            _output.trySend(Output.Cancelled)
        } else {
            _state.update { it.copy(showDiscardDialog = true) }
        }
    }

    fun confirmDiscard() {
        extractJob?.cancel()
        _state.update { it.copy(showDiscardDialog = false) }
        _output.trySend(Output.Cancelled)
    }

    fun cancelDiscard() {
        _state.update { it.copy(showDiscardDialog = false) }
    }

    sealed class Output {
        data class Extracted(val recipe: ExtractedRecipeData, val hasCoverPhoto: Boolean) : Output()

        data object Cancelled : Output()
    }
}
