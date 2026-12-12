@file:Suppress("ktlint:standard:filename")

package com.plusmobileapps.chefmate.util

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
actual fun rememberMultiImagePickerLauncher(
    maxItems: Int,
    onResult: (List<PickedImage>) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnResult = rememberUpdatedState(onResult)
    // PickMultipleVisualMedia rejects a limit below 2, so a single-photo request uses
    // PickVisualMedia.
    val multiLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.PickMultipleVisualMedia(maxItems.coerceAtLeast(2)),
        ) { uris ->
            scope.launch {
                val images =
                    withContext(Dispatchers.IO) {
                        uris.take(maxItems).mapNotNull { context.readNormalizedImage(it) }
                    }
                currentOnResult.value(images)
            }
        }
    val singleLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            scope.launch {
                val image = uri?.let {
                    withContext(Dispatchers.IO) { context.readNormalizedImage(it) }
                }
                currentOnResult.value(listOfNotNull(image))
            }
        }
    return remember(multiLauncher, singleLauncher, maxItems) {
        {
            val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            if (maxItems >= 2) multiLauncher.launch(request) else singleLauncher.launch(request)
        }
    }
}

@Composable
actual fun rememberCameraCaptureLauncher(onResult: (PickedImage?) -> Unit): (() -> Unit)? {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnResult = rememberUpdatedState(onResult)
    val hasCamera = remember {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    }
    // The capture target outlives a configuration change (or the activity being recreated while
    // the camera app is in front), so keep it saveable rather than in plain remember.
    var pendingUri by rememberSaveable { mutableStateOf<String?>(null) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
            val uri = pendingUri?.let(Uri::parse)
            pendingUri = null
            if (uri == null) {
                currentOnResult.value(null)
                return@rememberLauncherForActivityResult
            }
            scope.launch {
                val image =
                    withContext(Dispatchers.IO) {
                        val result = if (saved) context.readNormalizedImage(uri) else null
                        runCatching { context.contentResolver.delete(uri, null, null) }
                        result
                    }
                currentOnResult.value(image)
            }
        }
    if (!hasCamera) return null
    return remember(launcher) {
        {
            val directory = File(context.cacheDir, CAMERA_CACHE_DIR).apply { mkdirs() }
            val file = File.createTempFile("scan_", ".jpg", directory)
            val uri =
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}$CAMERA_AUTHORITY_SUFFIX",
                    file,
                )
            pendingUri = uri.toString()
            launcher.launch(uri)
        }
    }
}

/** Matches the `<provider>` authority declared in this module's AndroidManifest.xml. */
private const val CAMERA_AUTHORITY_SUFFIX = ".chefmate.camera"

/** Matches the `cache-path` in `res/xml/chefmate_camera_paths.xml`. */
private const val CAMERA_CACHE_DIR = "camera"

/**
 * FileProvider subclass so the camera hand-off gets its own `<provider>` entry and can't collide
 * with a plain `androidx.core.content.FileProvider` declared by the app or another library.
 */
class ChefMateCameraFileProvider : FileProvider()

private fun Context.readNormalizedImage(uri: Uri): PickedImage? {
    val bytes =
        runCatching { contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            ?: return null
    val jpeg = normalizeToUprightJpeg(bytes, SCAN_IMAGE_MAX_DIMENSION) ?: return null
    return PickedImage(bytes = jpeg, fileExtension = "jpg")
}

/**
 * Decodes [bytes], applies the EXIF orientation (camera JPEGs are usually stored sideways with an
 * orientation tag that `BitmapFactory` ignores), downscales to [maxDimension] on the longest edge,
 * and re-encodes as JPEG. Returns `null` if the bytes can't be decoded.
 */
internal fun normalizeToUprightJpeg(bytes: ByteArray, maxDimension: Int): ByteArray? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    // Power-of-two subsampling keeps the decode cheap; the exact scale happens in the matrix.
    var sampleSize = 1
    while (max(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >= maxDimension) {
        sampleSize *= 2
    }
    val decoded =
        BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sampleSize },
        ) ?: return null

    val orientation = runCatching {
        ExifInterface(ByteArrayInputStream(bytes))
            .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    }
        .getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.postRotate(90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.postRotate(270f)
            matrix.postScale(-1f, 1f)
        }
    }
    val scale = min(1f, maxDimension.toFloat() / max(decoded.width, decoded.height))
    if (scale < 1f) matrix.postScale(scale, scale)
    val output =
        if (matrix.isIdentity) decoded
        else Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    return ByteArrayOutputStream().use { stream ->
        output.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
        stream.toByteArray()
    }
}

private const val JPEG_QUALITY = 85
