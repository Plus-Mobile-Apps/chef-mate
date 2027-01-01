@file:Suppress("ktlint:standard:filename")

package com.plusmobileapps.chefmate.ui.components

import androidx.compose.runtime.Composable

/** The macOS app builds its context menus in SwiftUI, so the content passes straight through. */
@Composable
actual fun PlusContextMenuArea(
    items: () -> List<PlusContextMenuItem>,
    content: @Composable () -> Unit,
) {
    content()
}
