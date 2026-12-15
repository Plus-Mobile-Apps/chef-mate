package com.plusmobileapps.chefmate.util

import androidx.compose.runtime.Composable

/**
 * Longest edge, in pixels, that scanned photos are normalized to. Large enough for a vision model
 * to read small cookbook print, small enough that several pages fit in one extraction request.
 */
const val SCAN_IMAGE_MAX_DIMENSION: Int = 2048

/**
 * Returns a launcher that opens the platform's image picker allowing up to [maxItems] photos. The
 * callback receives the picked images in selection order — each re-encoded as an upright JPEG no
 * larger than [SCAN_IMAGE_MAX_DIMENSION] on its longest edge — or an empty list if the user
 * cancelled. Images that fail to load are dropped.
 */
@Composable
expect fun rememberMultiImagePickerLauncher(
    maxItems: Int,
    onResult: (List<PickedImage>) -> Unit,
): () -> Unit

/**
 * Returns a launcher that opens the device camera to take one photo, or `null` when the platform
 * has no camera (desktop, the iOS simulator). The callback receives the photo as an upright JPEG no
 * larger than [SCAN_IMAGE_MAX_DIMENSION] on its longest edge, or `null` if the user cancelled.
 */
@Composable
expect fun rememberCameraCaptureLauncher(onResult: (PickedImage?) -> Unit): (() -> Unit)?
