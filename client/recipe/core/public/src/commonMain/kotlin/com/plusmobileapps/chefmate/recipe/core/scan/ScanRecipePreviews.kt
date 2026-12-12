package com.plusmobileapps.chefmate.recipe.core.scan

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.plusmobileapps.chefmate.recipe.core.scan.ScanRecipeBloc.CoverPhoto
import com.plusmobileapps.chefmate.recipe.core.scan.ScanRecipeBloc.Model
import com.plusmobileapps.chefmate.recipe.core.scan.ScanRecipeBloc.ScanPhoto
import com.plusmobileapps.chefmate.text.FixedString
import com.plusmobileapps.chefmate.ui.theme.ChefMateTheme
import com.plusmobileapps.chefmate.util.PickedImage
import kotlinx.coroutines.flow.MutableStateFlow

// Previews have no decodable image bytes, so thumbnails render as their placeholder surfaces —
// enough to pin the layout (carousel, selection, cover badge) in screenshot tests.
private val previewPhotos = (1L..3L).map { ScanPhoto(id = it, bytes = ByteArray(0)) }

val previewScanRecipeEmptyModel: Model = Model()

val previewScanRecipePhotosModel: Model =
    Model(
        photos = previewPhotos,
        selectedPhotoId = 2L,
        coverPhoto = CoverPhoto(sourcePhotoId = 2L, bytes = ByteArray(0)),
    )

val previewScanRecipeExtractingModel: Model = previewScanRecipePhotosModel.copy(isExtracting = true)

val previewScanRecipeErrorModel: Model =
    previewScanRecipePhotosModel.copy(
        error =
            FixedString(
                "We couldn’t read a recipe from those photos. Try clearer shots of the full recipe.",
            ),
    )

/** Fake bloc pinned to [model] for previews and screenshot tests. */
fun previewScanRecipeBloc(model: Model): ScanRecipeBloc =
    object : ScanRecipeBloc {
        override val state = MutableStateFlow(model)

        override fun onPhotosAdded(photos: List<PickedImage>) = Unit

        override fun onPhotoSelected(photoId: Long) = Unit

        override fun onRemovePhotoClicked(photoId: Long) = Unit

        override fun onCoverPhotoCropped(photoId: Long, croppedBytes: ByteArray) = Unit

        override fun onClearCoverPhotoClicked() = Unit

        override fun onExtractClicked() = Unit

        override fun onErrorDismissed() = Unit

        override fun onDiscardConfirmed() = Unit

        override fun onDiscardCancelled() = Unit

        override fun onBackClicked() = Unit
    }

/** Renders [model] with both capture affordances shown (as on a phone with a camera). */
@Composable
fun ScanRecipePreviewContent(model: Model, hasCamera: Boolean = true) {
    ScanRecipeContent(
        state = model,
        bloc = previewScanRecipeBloc(model),
        onTakePhoto = if (hasCamera) ({}) else null,
        onChoosePhotos = {},
    )
}

@Preview
@Composable
internal fun ScanRecipeEmptyPreview() {
    ChefMateTheme { ScanRecipePreviewContent(previewScanRecipeEmptyModel) }
}

@Preview
@Composable
internal fun ScanRecipePhotosPreview() {
    ChefMateTheme { ScanRecipePreviewContent(previewScanRecipePhotosModel) }
}
