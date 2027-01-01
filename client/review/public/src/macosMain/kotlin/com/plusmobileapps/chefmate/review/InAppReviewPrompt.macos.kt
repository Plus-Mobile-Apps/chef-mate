@file:Suppress("ktlint:standard:filename")

package com.plusmobileapps.chefmate.review

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState

/** The macOS app asks through SwiftUI's `requestReview` (`GlobalHosts.swift`), never from here. */
@Composable
internal actual fun InAppReviewPrompt(onFinished: () -> Unit) {
    val currentOnFinished = rememberUpdatedState(onFinished)
    LaunchedEffect(Unit) { currentOnFinished.value() }
}
