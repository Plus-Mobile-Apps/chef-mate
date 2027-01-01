package com.plusmobileapps.chefmate

import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.OsFamily
import kotlin.native.Platform as NativePlatform

/**
 * The native macOS app reports [Platform.JVM], the value the desktop app already uses: feature
 * flags and release notes target "desktop" by that name, and a new enum entry would have to be
 * added to the backend's platform constraints and the admin console first.
 */
@OptIn(ExperimentalNativeApi::class)
actual val currentPlatform: Platform =
    if (NativePlatform.osFamily == OsFamily.MACOSX) Platform.JVM else Platform.IOS
