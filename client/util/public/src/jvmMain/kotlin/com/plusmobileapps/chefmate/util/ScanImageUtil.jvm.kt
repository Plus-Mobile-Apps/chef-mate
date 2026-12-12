@file:Suppress("ktlint:standard:filename")

package com.plusmobileapps.chefmate.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import java.awt.FileDialog
import java.awt.Frame
import java.io.FilenameFilter
import javax.swing.SwingUtilities
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface

private val scanImageExtensions = setOf("jpg", "jpeg", "png", "webp", "gif", "heic")

@Composable
actual fun rememberMultiImagePickerLauncher(
    maxItems: Int,
    onResult: (List<PickedImage>) -> Unit,
): () -> Unit {
    val currentOnResult = rememberUpdatedState(onResult)
    return remember(maxItems) {
        {
            SwingUtilities.invokeLater {
                val dialog =
                    FileDialog(null as Frame?, "Select recipe photos", FileDialog.LOAD).apply {
                        isMultipleMode = maxItems > 1
                        filenameFilter = FilenameFilter { _, name ->
                            name.substringAfterLast('.', "").lowercase() in scanImageExtensions
                        }
                        isVisible = true
                    }
                val images =
                    dialog.files
                        .orEmpty()
                        .filter { it.canRead() }
                        .take(maxItems)
                        .mapNotNull { file ->
                            val jpeg =
                                runCatching {
                                    downscaleToJpeg(file.readBytes(), SCAN_IMAGE_MAX_DIMENSION)
                                }
                                    .getOrNull() ?: return@mapNotNull null
                            PickedImage(bytes = jpeg, fileExtension = "jpg")
                        }
                currentOnResult.value(images)
            }
        }
    }
}

/** Desktop has no camera capture flow; callers fall back to the file picker. */
@Composable
actual fun rememberCameraCaptureLauncher(onResult: (PickedImage?) -> Unit): (() -> Unit)? = null

private fun downscaleToJpeg(bytes: ByteArray, maxDimension: Int): ByteArray {
    val image = Image.makeFromEncoded(bytes)
    val scale = min(1f, maxDimension.toFloat() / max(image.width, image.height))
    val width = (image.width * scale).roundToInt().coerceAtLeast(1)
    val height = (image.height * scale).roundToInt().coerceAtLeast(1)
    val surface = Surface.makeRasterN32Premul(width, height)
    surface.canvas.drawImageRect(
        image,
        Rect.makeWH(image.width.toFloat(), image.height.toFloat()),
        Rect.makeWH(width.toFloat(), height.toFloat()),
    )
    return surface.makeImageSnapshot().encodeToData(EncodedImageFormat.JPEG, 85)?.bytes
        ?: error("JPEG encode failed")
}
