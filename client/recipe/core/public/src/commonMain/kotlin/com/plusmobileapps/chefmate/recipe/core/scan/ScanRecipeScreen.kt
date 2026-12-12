package com.plusmobileapps.chefmate.recipe.core.scan

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import chefmate.client.recipe.core.public.generated.resources.Res
import chefmate.client.recipe.core.public.generated.resources.scan_recipe_add_photo
import chefmate.client.recipe.core.public.generated.resources.scan_recipe_choose_photos
import chefmate.client.recipe.core.public.generated.resources.scan_recipe_clear_cover
import chefmate.client.recipe.core.public.generated.resources.scan_recipe_cover_badge
import chefmate.client.recipe.core.public.generated.resources.scan_recipe_discard_cancel
import chefmate.client.recipe.core.public.generated.resources.scan_recipe_discard_confirm
import chefmate.client.recipe.core.public.generated.resources.scan_recipe_discard_message
import chefmate.client.recipe.core.public.generated.resources.scan_recipe_discard_title
import chefmate.client.recipe.core.public.generated.resources.scan_recipe_empty_body
import chefmate.client.recipe.core.public.generated.resources.scan_recipe_empty_title
import chefmate.client.recipe.core.public.generated.resources.scan_recipe_extract
import chefmate.client.recipe.core.public.generated.resources.scan_recipe_extracting_message
import chefmate.client.recipe.core.public.generated.resources.scan_recipe_extracting_title
import chefmate.client.recipe.core.public.generated.resources.scan_recipe_failed_title
import chefmate.client.recipe.core.public.generated.resources.scan_recipe_page
import chefmate.client.recipe.core.public.generated.resources.scan_recipe_photo_count
import chefmate.client.recipe.core.public.generated.resources.scan_recipe_recrop_cover
import chefmate.client.recipe.core.public.generated.resources.scan_recipe_remove_photo
import chefmate.client.recipe.core.public.generated.resources.scan_recipe_set_cover
import chefmate.client.recipe.core.public.generated.resources.scan_recipe_take_photo
import chefmate.client.recipe.core.public.generated.resources.scan_recipe_title
import coil3.compose.AsyncImage
import com.plusmobileapps.chefmate.recipe.core.edit.CropPhotoOverlay
import com.plusmobileapps.chefmate.recipe.core.scan.ScanRecipeBloc.Model
import com.plusmobileapps.chefmate.recipe.core.scan.ScanRecipeBloc.ScanPhoto
import com.plusmobileapps.chefmate.text.FixedString
import com.plusmobileapps.chefmate.text.PhraseModel
import com.plusmobileapps.chefmate.text.asTextData
import com.plusmobileapps.chefmate.ui.components.PlusButton
import com.plusmobileapps.chefmate.ui.components.PlusButtonVariant
import com.plusmobileapps.chefmate.ui.components.PlusDialog
import com.plusmobileapps.chefmate.ui.components.PlusDialogScaffold
import com.plusmobileapps.chefmate.ui.components.PlusHeaderContainer
import com.plusmobileapps.chefmate.ui.components.PlusHeaderData
import com.plusmobileapps.chefmate.ui.components.PlusIconButton
import com.plusmobileapps.chefmate.ui.components.PlusLoadingIndicator
import com.plusmobileapps.chefmate.ui.theme.ChefMateTheme
import com.plusmobileapps.chefmate.util.PickedImage
import com.plusmobileapps.chefmate.util.cropImageToSquare
import com.plusmobileapps.chefmate.util.decodeImageBitmap
import com.plusmobileapps.chefmate.util.rememberCameraCaptureLauncher
import com.plusmobileapps.chefmate.util.rememberMultiImagePickerLauncher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

private val ThumbnailWidth = 72.dp
private val ThumbnailHeight = 96.dp

@Composable
fun ScanRecipeScreen(bloc: ScanRecipeBloc, modifier: Modifier = Modifier) {
    val state by bloc.state.collectAsState()
    val onPhotosAdded: (List<PickedImage>) -> Unit = bloc::onPhotosAdded
    val takePhoto = rememberCameraCaptureLauncher { picked ->
        picked?.let { onPhotosAdded(listOf(it)) }
    }
    val choosePhotos =
        rememberMultiImagePickerLauncher(
            maxItems = state.remainingPhotoSlots.coerceAtLeast(1),
            onResult = onPhotosAdded,
        )
    ScanRecipeContent(
        state = state,
        bloc = bloc,
        onTakePhoto = takePhoto,
        onChoosePhotos = choosePhotos,
        modifier = modifier,
    )
}

/**
 * The screen body with the platform launchers hoisted out, so previews and screenshot tests can
 * render it without a camera or photo picker. [onTakePhoto] is null when there's no camera.
 */
@Composable
fun ScanRecipeContent(
    state: Model,
    bloc: ScanRecipeBloc,
    onTakePhoto: (() -> Unit)?,
    onChoosePhotos: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingCrop by remember { mutableStateOf<PendingCoverCrop?>(null) }
    var isCropping by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val startCrop: (ScanPhoto) -> Unit = { photo ->
        scope.launch {
            val bitmap = runCatching {
                withContext(Dispatchers.Default) { decodeImageBitmap(photo.bytes) }
            }
                .getOrNull()
            if (bitmap != null) pendingCrop = PendingCoverCrop(photo = photo, bitmap = bitmap)
        }
    }

    Box(modifier = modifier.fillMaxSize().testTag(ScanRecipeTestTags.SCREEN)) {
        PlusHeaderContainer(
            modifier = Modifier.fillMaxSize(),
            data =
                PlusHeaderData.Child(
                    title = Res.string.scan_recipe_title.asTextData(),
                    onBackClick = bloc::onBackClicked,
                ),
            scrollEnabled = false,
        ) {
            Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
                val selected = state.selectedPhoto
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (selected == null) {
                        EmptyState(onTakePhoto = onTakePhoto, onChoosePhotos = onChoosePhotos)
                    } else {
                        SelectedPhoto(
                            state = state,
                            photo = selected,
                            onSetCover = { startCrop(selected) },
                            onClearCover = bloc::onClearCoverPhotoClicked,
                        )
                    }
                }
                if (state.photos.isNotEmpty()) {
                    PhotoCarousel(
                        state = state,
                        onPhotoSelected = bloc::onPhotoSelected,
                        onRemovePhoto = bloc::onRemovePhotoClicked,
                        onTakePhoto = onTakePhoto,
                        onChoosePhotos = onChoosePhotos,
                    )
                    PlusButton(
                        text = Res.string.scan_recipe_extract.asTextData(),
                        enabled = state.canExtract,
                        isLoading = state.isExtracting,
                        onClick = bloc::onExtractClicked,
                        modifier =
                            Modifier.fillMaxWidth()
                                .padding(
                                    horizontal = ChefMateTheme.dimens.paddingNormal,
                                    vertical = ChefMateTheme.dimens.paddingSmall,
                                )
                                .testTag(ScanRecipeTestTags.EXTRACT),
                    )
                }
            }
        }
    }

    if (state.isExtracting) ExtractingDialog()

    state.error?.let { error ->
        PlusDialog(
            title = Res.string.scan_recipe_failed_title.asTextData(),
            message = error,
            onConfirmClick = bloc::onErrorDismissed,
            onDismissRequest = bloc::onErrorDismissed,
        )
    }

    if (state.showDiscardDialog) {
        PlusDialog(
            title = Res.string.scan_recipe_discard_title.asTextData(),
            message = Res.string.scan_recipe_discard_message.asTextData(),
            confirmButtonText = Res.string.scan_recipe_discard_confirm.asTextData(),
            dismissButtonText = Res.string.scan_recipe_discard_cancel.asTextData(),
            onConfirmClick = bloc::onDiscardConfirmed,
            onDismissRequest = bloc::onDiscardCancelled,
        )
    }

    pendingCrop?.let { crop ->
        CropPhotoOverlay(
            bitmap = crop.bitmap,
            isProcessing = isCropping,
            onCancel = { pendingCrop = null },
            onConfirm = { srcX, srcY, srcSize ->
                isCropping = true
                scope.launch {
                    try {
                        val cropped =
                            withContext(Dispatchers.Default) {
                                cropImageToSquare(
                                    bytes = crop.photo.bytes,
                                    srcX = srcX,
                                    srcY = srcY,
                                    srcSize = srcSize,
                                )
                            }
                        bloc.onCoverPhotoCropped(crop.photo.id, cropped)
                    } finally {
                        isCropping = false
                        pendingCrop = null
                    }
                }
            },
        )
    }
}

private class PendingCoverCrop(val photo: ScanPhoto, val bitmap: ImageBitmap)

@Composable
private fun EmptyState(onTakePhoto: (() -> Unit)?, onChoosePhotos: () -> Unit) {
    Column(
        modifier =
            Modifier.fillMaxSize()
                .padding(ChefMateTheme.dimens.paddingLarge)
                .testTag(ScanRecipeTestTags.EMPTY_STATE),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement =
            spacedBy(ChefMateTheme.dimens.paddingNormal, Alignment.CenterVertically),
    ) {
        Icon(
            imageVector = Icons.Filled.DocumentScanner,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(64.dp),
        )
        Text(
            text = stringResource(Res.string.scan_recipe_empty_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(Res.string.scan_recipe_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(
            modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth(),
            verticalArrangement = spacedBy(ChefMateTheme.dimens.paddingSmall),
        ) {
            if (onTakePhoto != null) {
                PlusButton(
                    text = Res.string.scan_recipe_take_photo.asTextData(),
                    onClick = onTakePhoto,
                    modifier = Modifier.fillMaxWidth().testTag(ScanRecipeTestTags.TAKE_PHOTO),
                )
            }
            PlusButton(
                text = Res.string.scan_recipe_choose_photos.asTextData(),
                variant =
                    if (onTakePhoto != null) PlusButtonVariant.SECONDARY
                    else PlusButtonVariant.PRIMARY,
                onClick = onChoosePhotos,
                modifier = Modifier.fillMaxWidth().testTag(ScanRecipeTestTags.CHOOSE_PHOTOS),
            )
        }
    }
}

@Composable
private fun SelectedPhoto(
    state: Model,
    photo: ScanPhoto,
    onSetCover: () -> Unit,
    onClearCover: () -> Unit,
) {
    val isCoverSource = state.coverPhoto?.sourcePhotoId == photo.id
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = ChefMateTheme.dimens.paddingNormal),
        verticalArrangement = spacedBy(ChefMateTheme.dimens.paddingSmall),
    ) {
        Box(
            modifier =
                Modifier.weight(1f)
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .testTag(ScanRecipeTestTags.SELECTED_PREVIEW),
        ) {
            AsyncImage(
                model = photo.bytes,
                contentDescription = pageLabel(state, photo),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
            if (isCoverSource) {
                CoverBadge(
                    modifier =
                        Modifier.align(Alignment.TopStart)
                            .padding(ChefMateTheme.dimens.paddingSmall),
                )
            }
        }
        CoverPhotoRow(
            state = state,
            isCoverSource = isCoverSource,
            onSetCover = onSetCover,
            onClearCover = onClearCover,
        )
    }
}

/**
 * The cover-photo controls for the photo in the preview: crop it into the recipe photo, or — when
 * it already is the source — recrop or remove it. A thumbnail of the current crop is shown when any
 * cover is chosen so the user can see what the recipe photo will look like.
 */
@Composable
private fun CoverPhotoRow(
    state: Model,
    isCoverSource: Boolean,
    onSetCover: () -> Unit,
    onClearCover: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = spacedBy(ChefMateTheme.dimens.paddingSmall),
    ) {
        state.coverPhoto?.let { cover ->
            AsyncImage(
                model = cover.bytes,
                contentDescription = stringResource(Res.string.scan_recipe_cover_badge),
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier.size(40.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        }
        OutlinedButton(
            onClick = onSetCover,
            enabled = !state.isExtracting,
            modifier = Modifier.weight(1f).testTag(ScanRecipeTestTags.SET_COVER),
        ) {
            Icon(
                imageVector = Icons.Filled.Crop,
                contentDescription = null,
                modifier = Modifier.padding(end = ChefMateTheme.dimens.paddingSmall),
            )
            Text(
                stringResource(
                    if (isCoverSource) Res.string.scan_recipe_recrop_cover
                    else Res.string.scan_recipe_set_cover,
                ),
            )
        }
        if (state.coverPhoto != null) {
            PlusIconButton(
                icon = Icons.Filled.Delete,
                contentDescription = stringResource(Res.string.scan_recipe_clear_cover),
                onClick = onClearCover,
                enabled = !state.isExtracting,
                modifier = Modifier.testTag(ScanRecipeTestTags.CLEAR_COVER),
            )
        }
    }
}

@Composable
private fun CoverBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Row(
            modifier =
                Modifier.padding(
                    horizontal = ChefMateTheme.dimens.paddingSmall,
                    vertical = ChefMateTheme.dimens.paddingExtraSmall,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = spacedBy(ChefMateTheme.dimens.paddingExtraSmall),
        ) {
            Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(
                text = stringResource(Res.string.scan_recipe_cover_badge),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun PhotoCarousel(
    state: Model,
    onPhotoSelected: (Long) -> Unit,
    onRemovePhoto: (Long) -> Unit,
    onTakePhoto: (() -> Unit)?,
    onChoosePhotos: () -> Unit,
) {
    val listState = rememberLazyListState()
    // Keep the newest capture in view as photos are added, so each scan visibly lands in the row.
    LaunchedEffect(state.photos.size) {
        if (state.photos.isNotEmpty()) listState.animateScrollToItem(state.photos.lastIndex)
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = ChefMateTheme.dimens.paddingNormal),
        verticalArrangement = spacedBy(ChefMateTheme.dimens.paddingSmall),
    ) {
        Text(
            text =
                PhraseModel(
                        Res.string.scan_recipe_photo_count,
                        "count" to FixedString(state.photos.size.toString()),
                        "max" to FixedString(state.maxPhotos.toString()),
                    )
                    .localized(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = ChefMateTheme.dimens.paddingNormal),
        )
        LazyRow(
            state = listState,
            modifier =
                Modifier.fillMaxWidth()
                    .height(ThumbnailHeight)
                    .testTag(ScanRecipeTestTags.CAROUSEL),
            contentPadding =
                PaddingValues(
                    horizontal = ChefMateTheme.dimens.paddingNormal,
                ),
            horizontalArrangement = spacedBy(ChefMateTheme.dimens.paddingSmall),
        ) {
            itemsIndexed(state.photos, key = { _, photo -> photo.id }) { index, photo ->
                PhotoThumbnail(
                    photo = photo,
                    pageNumber = index + 1,
                    isSelected = photo.id == state.selectedPhoto?.id,
                    isCoverSource = photo.id == state.coverPhoto?.sourcePhotoId,
                    enabled = !state.isExtracting,
                    onClick = { onPhotoSelected(photo.id) },
                    onRemove = { onRemovePhoto(photo.id) },
                    modifier = Modifier.animateItem(),
                )
            }
            if (state.canAddPhotos) {
                if (onTakePhoto != null) {
                    item(key = "take_photo") {
                        AddPhotoTile(
                            icon = Icons.Filled.PhotoCamera,
                            label = stringResource(Res.string.scan_recipe_take_photo),
                            onClick = onTakePhoto,
                            modifier = Modifier.testTag(ScanRecipeTestTags.TAKE_PHOTO),
                        )
                    }
                }
                item(key = "choose_photos") {
                    AddPhotoTile(
                        icon = Icons.Filled.AddPhotoAlternate,
                        label = stringResource(Res.string.scan_recipe_add_photo),
                        onClick = onChoosePhotos,
                        modifier = Modifier.testTag(ScanRecipeTestTags.CHOOSE_PHOTOS),
                    )
                }
            }
        }
    }
}

@Composable
private fun PhotoThumbnail(
    photo: ScanPhoto,
    pageNumber: Int,
    isSelected: Boolean,
    isCoverSource: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pageLabel =
        PhraseModel(Res.string.scan_recipe_page, "number" to FixedString(pageNumber.toString()))
            .localized()
    val removeLabel =
        PhraseModel(
                Res.string.scan_recipe_remove_photo,
                "number" to FixedString(pageNumber.toString()),
            )
            .localized()
    Box(
        modifier =
            modifier
                .size(width = ThumbnailWidth, height = ThumbnailHeight)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(
                    border =
                        if (isSelected) BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
                        else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = MaterialTheme.shapes.medium,
                )
                .clickable(enabled = enabled, onClick = onClick)
                .semantics {
                    contentDescription = pageLabel
                    selected = isSelected
                }
                .testTag(ScanRecipeTestTags.thumbnail(photo.id)),
    ) {
        AsyncImage(
            model = photo.bytes,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Text(
            text = pageNumber.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimary,
            modifier =
                Modifier.align(Alignment.BottomStart)
                    .padding(ChefMateTheme.dimens.paddingExtraSmall)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
        )
        if (isCoverSource) {
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = stringResource(Res.string.scan_recipe_cover_badge),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier =
                    Modifier.align(Alignment.BottomEnd)
                        .padding(ChefMateTheme.dimens.paddingExtraSmall)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                        .padding(2.dp)
                        .size(14.dp),
            )
        }
        if (enabled) {
            Box(
                modifier =
                    Modifier.align(Alignment.TopEnd)
                        .padding(ChefMateTheme.dimens.paddingExtraSmall)
                        .size(24.dp)
                        .clip(CircleShape)
                        // Fixed (not theme) colours: this sits over a photo in both light and dark.
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable(onClick = onRemove)
                        .semantics { contentDescription = removeLabel }
                        .testTag(ScanRecipeTestTags.removePhoto(photo.id)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun AddPhotoTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .size(width = ThumbnailWidth, height = ThumbnailHeight)
                .clip(MaterialTheme.shapes.medium)
                .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                .clickable(onClick = onClick)
                .padding(ChefMateTheme.dimens.paddingExtraSmall),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement =
            spacedBy(ChefMateTheme.dimens.paddingExtraSmall, Alignment.CenterVertically),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** Non-cancellable progress dialog while the photos are being read into a recipe. */
@Composable
private fun ExtractingDialog() {
    PlusDialogScaffold(
        modifier = Modifier.testTag(ScanRecipeTestTags.EXTRACTING),
        header = { Text(stringResource(Res.string.scan_recipe_extracting_title)) },
        content = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = spacedBy(ChefMateTheme.dimens.paddingNormal),
            ) {
                PlusLoadingIndicator(modifier = Modifier.size(32.dp))
                Text(stringResource(Res.string.scan_recipe_extracting_message))
            }
        },
    )
}

@Composable
private fun pageLabel(state: Model, photo: ScanPhoto): String =
    PhraseModel(
            Res.string.scan_recipe_page,
            "number" to FixedString((state.photos.indexOf(photo) + 1).toString()),
        )
        .localized()
