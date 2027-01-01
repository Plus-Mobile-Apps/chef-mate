@file:Suppress("ktlint:standard:filename")

package com.plusmobileapps.chefmate.ui

import androidx.compose.runtime.Composable

/** The macOS app is SwiftUI and keeps the display awake itself (see `MacPresenters.swift`). */
@Composable actual fun KeepScreenOn() = Unit
