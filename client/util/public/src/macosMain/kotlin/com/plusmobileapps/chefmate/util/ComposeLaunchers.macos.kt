package com.plusmobileapps.chefmate.util

import androidx.compose.runtime.Composable
import platform.AppKit.NSPasteboard
import platform.AppKit.NSPasteboardTypeString
import platform.AppKit.NSWorkspace
import platform.Foundation.NSURL

// Launchers the shared Compose screens use. The macOS app is SwiftUI end to end and picks and saves
// files with its own `fileImporter` / `fileExporter`, so the pickers here only report "cancelled".

@Composable
actual fun rememberEmailLauncher(): (email: String) -> Unit = { email ->
    NSURL.URLWithString("mailto:$email")?.let { NSWorkspace.sharedWorkspace.openURL(it) }
}

@Composable
actual fun rememberShareLauncher(): (text: String) -> Boolean = { text ->
    NSPasteboard.generalPasteboard.run {
        clearContents()
        setString(text, forType = NSPasteboardTypeString)
    }
}

@Composable
actual fun rememberImagePickerLauncher(onResult: (PickedImage?) -> Unit): () -> Unit = {
    onResult(null)
}

@Composable
actual fun rememberMultiImagePickerLauncher(
    maxItems: Int,
    onResult: (List<PickedImage>) -> Unit,
): () -> Unit = { onResult(emptyList()) }

@Composable
actual fun rememberCameraCaptureLauncher(onResult: (PickedImage?) -> Unit): (() -> Unit)? = null

@Composable
actual fun rememberZipPickerLauncher(onResult: (PickedFile?) -> Unit): () -> Unit = {
    onResult(null)
}

@Composable
actual fun rememberZipSaveLauncher(
    onResult: (Boolean) -> Unit,
): (fileName: String, bytes: ByteArray) -> Unit = { _, _ -> onResult(false) }
