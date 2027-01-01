@file:Suppress("UNUSED_PARAMETER")

package com.plusmobileapps.chefmate.browser

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.arkivanov.essenty.instancekeeper.InstanceKeeper

/**
 * The macOS app's browser is a native `WKWebView` (`BrowserWebView.swift`); nothing renders this.
 */
@Composable
actual fun PlatformWebView(
    url: String,
    onUrlLoaded: (String) -> Unit,
    onLoadingChanged: (Boolean) -> Unit,
    onCanNavigateChanged: (canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    goBackTrigger: Int,
    goForwardTrigger: Int,
    captureHtmlTrigger: Int,
    onHtmlCaptured: (String?) -> Unit,
    onTitleChanged: (String?) -> Unit,
    instanceKeeper: InstanceKeeper,
    modifier: Modifier,
) = Unit
