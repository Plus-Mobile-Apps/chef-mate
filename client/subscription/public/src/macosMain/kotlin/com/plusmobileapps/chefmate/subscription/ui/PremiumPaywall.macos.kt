package com.plusmobileapps.chefmate.subscription.ui

import androidx.compose.runtime.Composable

/** purchases-kmp has no macOS artifact, so the macOS app sells nothing yet. */
internal actual val isPaywallAvailable: Boolean = false

@Composable internal actual fun StorePaywall(onDismiss: () -> Unit) = Unit
