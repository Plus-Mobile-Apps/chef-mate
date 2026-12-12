package com.plusmobileapps.chefmate.recipe.core.scan

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.plusmobileapps.chefmate.BackClickBloc
import com.plusmobileapps.chefmate.BlocContext
import com.plusmobileapps.chefmate.Consumer
import com.plusmobileapps.chefmate.recipe.data.ExtractedRecipeData
import com.plusmobileapps.chefmate.text.TextData
import com.plusmobileapps.chefmate.ui.ComposeScreen
import com.plusmobileapps.chefmate.util.PickedImage
import kotlinx.coroutines.flow.StateFlow

/**
 * "Scan from photo": the user captures or picks one or more photos of a recipe (e.g. both pages of
 * a cookbook spread), which collect in a carousel; one Gemini vision request then extracts a single
 * recipe from all of them. Optionally one photo is cropped into the recipe's cover photo, which the
 * editor picks up via [com.plusmobileapps.chefmate.recipe.data.PendingRecipePhotoStore].
 *
 * Photos are held in memory only: they don't survive process death (the screen reopens empty).
 */
interface ScanRecipeBloc : BackClickBloc, ComposeScreen {
    val state: StateFlow<Model>

    @Composable
    override fun Content(modifier: Modifier) {
        ScanRecipeScreen(bloc = this, modifier = modifier)
    }

    /** Photos were captured or picked; appended to the carousel up to [Model.maxPhotos]. */
    fun onPhotosAdded(photos: List<PickedImage>)

    /** A carousel thumbnail was tapped; shows that photo in the large preview. */
    fun onPhotoSelected(photoId: Long)

    /** Removes a photo (and the cover photo, if it was cropped from this one). */
    fun onRemovePhotoClicked(photoId: Long)

    /**
     * The user cropped [photoId] into [croppedBytes] (a square JPEG) to use as the recipe photo.
     */
    fun onCoverPhotoCropped(photoId: Long, croppedBytes: ByteArray)

    /** Clears the chosen cover photo; the recipe will be created without one. */
    fun onClearCoverPhotoClicked()

    /** Sends every photo to the extractor; on success emits [Output.Extracted]. */
    fun onExtractClicked()

    /** Dismisses [Model.error]. */
    fun onErrorDismissed()

    /** Confirms leaving the screen and discarding the captured photos. */
    fun onDiscardConfirmed()

    /** Keeps the user on the screen after the discard prompt. */
    fun onDiscardCancelled()

    data class Model(
        val photos: List<ScanPhoto> = emptyList(),
        val selectedPhotoId: Long? = null,
        val coverPhoto: CoverPhoto? = null,
        val isExtracting: Boolean = false,
        val error: TextData? = null,
        val showDiscardDialog: Boolean = false,
        val maxPhotos: Int = MAX_PHOTOS,
    ) {
        /** The photo in the large preview: the selected one, else the most recently added. */
        val selectedPhoto: ScanPhoto?
            get() = photos.firstOrNull { it.id == selectedPhotoId } ?: photos.lastOrNull()

        val remainingPhotoSlots: Int
            get() = (maxPhotos - photos.size).coerceAtLeast(0)

        val canAddPhotos: Boolean
            get() = remainingPhotoSlots > 0 && !isExtracting

        val canExtract: Boolean
            get() = photos.isNotEmpty() && !isExtracting
    }

    /**
     * A captured page. Equality is by [id] so the bytes aren't compared on every state emission.
     */
    class ScanPhoto(val id: Long, val bytes: ByteArray) {
        override fun equals(other: Any?): Boolean = other is ScanPhoto && other.id == id

        override fun hashCode(): Int = id.hashCode()

        override fun toString(): String = "ScanPhoto(id=$id, bytes=${bytes.size})"
    }

    /** The square crop chosen as the recipe photo, and which [ScanPhoto] it was cut from. */
    class CoverPhoto(val sourcePhotoId: Long, val bytes: ByteArray) {
        override fun equals(other: Any?): Boolean =
            other is CoverPhoto &&
                other.sourcePhotoId == sourcePhotoId &&
                other.bytes.contentEquals(bytes)

        override fun hashCode(): Int = 31 * sourcePhotoId.hashCode() + bytes.contentHashCode()

        override fun toString(): String =
            "CoverPhoto(sourcePhotoId=$sourcePhotoId, bytes=${bytes.size})"
    }

    sealed class Output {
        /**
         * A recipe was extracted. When [hasCoverPhoto] the cropped cover was stashed in the pending
         * photo store for the editor to consume.
         */
        data class Extracted(val recipe: ExtractedRecipeData, val hasCoverPhoto: Boolean) : Output()

        /** The user left without extracting. */
        data object Cancelled : Output()
    }

    fun interface Factory {
        fun create(context: BlocContext, output: Consumer<Output>): ScanRecipeBloc
    }

    companion object {
        /** Cap on photos per scan: keeps the single extraction request a sane size. */
        const val MAX_PHOTOS: Int = 8
    }
}
