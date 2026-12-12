@file:Suppress("ktlint:standard:filename")
@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package com.plusmobileapps.chefmate.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlin.math.max
import kotlin.math.min
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.PhotosUI.PHPickerConfiguration
import platform.PhotosUI.PHPickerFilter
import platform.PhotosUI.PHPickerResult
import platform.PhotosUI.PHPickerViewController
import platform.PhotosUI.PHPickerViewControllerDelegateProtocol
import platform.UIKit.UIApplication
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceType
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.posix.memcpy

@Composable
actual fun rememberMultiImagePickerLauncher(
    maxItems: Int,
    onResult: (List<PickedImage>) -> Unit,
): () -> Unit {
    val currentOnResult = rememberUpdatedState(onResult)
    return remember(maxItems) {
        {
            val configuration =
                PHPickerConfiguration().apply {
                    selectionLimit = maxItems.toLong()
                    filter = PHPickerFilter.imagesFilter()
                }
            val picker = PHPickerViewController(configuration = configuration)
            val delegate = MultiImagePickerDelegate { images -> currentOnResult.value(images) }
            picker.delegate = delegate
            retainedPickerDelegates[picker] = delegate
            scanTopViewController()
                ?.presentViewController(picker, animated = true, completion = null)
        }
    }
}

@Composable
actual fun rememberCameraCaptureLauncher(onResult: (PickedImage?) -> Unit): (() -> Unit)? {
    val currentOnResult = rememberUpdatedState(onResult)
    val launcher = remember {
        {
            val picker =
                UIImagePickerController().apply {
                    sourceType =
                        UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
                }
            val delegate = CameraDelegate { image -> currentOnResult.value(image) }
            picker.delegate = delegate
            retainedCameraDelegates[picker] = delegate
            scanTopViewController()
                ?.presentViewController(picker, animated = true, completion = null)
            Unit
        }
    }
    // The simulator (and camera-restricted devices) report no camera source.
    val available = remember {
        UIImagePickerController.isSourceTypeAvailable(
            UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera,
        )
    }
    return if (available) launcher else null
}

private val retainedPickerDelegates =
    mutableMapOf<PHPickerViewController, MultiImagePickerDelegate>()
private val retainedCameraDelegates = mutableMapOf<UIImagePickerController, CameraDelegate>()

private class MultiImagePickerDelegate(private val onResult: (List<PickedImage>) -> Unit) :
    NSObject(), PHPickerViewControllerDelegateProtocol {
    override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) {
        picker.dismissViewControllerAnimated(true, completion = null)
        retainedPickerDelegates.remove(picker)
        val results = didFinishPicking.filterIsInstance<PHPickerResult>()
        if (results.isEmpty()) {
            onResult(emptyList())
            return
        }
        // Loads complete on arbitrary queues; collect on main, then deliver in selection order.
        val loaded = arrayOfNulls<PickedImage>(results.size)
        var remaining = results.size
        results.forEachIndexed { index, result ->
            val provider = result.itemProvider
            // "public.image" lets the provider hand back HEIC/PNG/JPEG as-is; UIImage decodes all
            // of them and the normalize step re-encodes as JPEG.
            provider.loadDataRepresentationForTypeIdentifier("public.image") { data, _ ->
                val image = data?.let(::normalizeToUprightJpeg)
                dispatch_async(dispatch_get_main_queue()) {
                    loaded[index] = image
                    remaining -= 1
                    if (remaining == 0) onResult(loaded.filterNotNull())
                }
            }
        }
    }
}

private class CameraDelegate(private val onResult: (PickedImage?) -> Unit) :
    NSObject(), UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {
    override fun imagePickerController(
        picker: UIImagePickerController,
        didFinishPickingMediaWithInfo: Map<Any?, *>,
    ) {
        picker.dismissViewControllerAnimated(true, completion = null)
        retainedCameraDelegates.remove(picker)
        val image = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
        onResult(image?.let(::renderUprightJpeg))
    }

    override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
        picker.dismissViewControllerAnimated(true, completion = null)
        retainedCameraDelegates.remove(picker)
        onResult(null)
    }
}

private fun normalizeToUprightJpeg(data: NSData): PickedImage? =
    UIImage.imageWithData(data)?.let(::renderUprightJpeg)

/**
 * Redraws [image] at 1x into an upright bitmap capped at [SCAN_IMAGE_MAX_DIMENSION] (drawing
 * applies the `imageOrientation` camera photos carry) and encodes it as JPEG.
 */
private fun renderUprightJpeg(image: UIImage): PickedImage? {
    val (width, height) = image.size.useContents { width to height }
    if (width <= 0.0 || height <= 0.0) return null
    val scale = min(1.0, SCAN_IMAGE_MAX_DIMENSION / max(width, height))
    val targetWidth = width * scale
    val targetHeight = height * scale
    val format = UIGraphicsImageRendererFormat().apply { this.scale = 1.0 }
    val renderer =
        UIGraphicsImageRenderer(size = CGSizeMake(targetWidth, targetHeight), format = format)
    val upright = renderer.imageWithActions { _ ->
        image.drawInRect(CGRectMake(0.0, 0.0, targetWidth, targetHeight))
    }
    val jpeg = UIImageJPEGRepresentation(upright, 0.85) ?: return null
    return PickedImage(bytes = jpeg.toScanByteArray(), fileExtension = "jpg")
}

private fun NSData.toScanByteArray(): ByteArray {
    val size = length.toInt()
    if (size == 0) return ByteArray(0)
    return ByteArray(size).also { array ->
        array.usePinned { pinned -> memcpy(pinned.addressOf(0), this.bytes, length) }
    }
}

private fun scanTopViewController(): UIViewController? {
    val keyWindow =
        UIApplication.sharedApplication.connectedScenes
            .filterIsInstance<UIWindowScene>()
            .flatMap { it.windows.map { w -> w as UIWindow } }
            .firstOrNull { it.isKeyWindow() }
    var topVC: UIViewController? = keyWindow?.rootViewController
    while (topVC?.presentedViewController != null) {
        topVC = topVC.presentedViewController
    }
    return topVC
}
