package com.plusmobileapps.chefmate

import com.arkivanov.decompose.DefaultComponentContext
import com.arkivanov.essenty.backhandler.BackDispatcher
import com.arkivanov.essenty.lifecycle.LifecycleRegistry
import com.arkivanov.essenty.lifecycle.pause
import com.arkivanov.essenty.lifecycle.resume
import com.plusmobileapps.chefmate.aichat.impl.AppleOnDeviceLanguageModel
import com.plusmobileapps.chefmate.di.MacApplicationComponent
import com.plusmobileapps.chefmate.ondevice.OnDeviceTextGenerator
import com.plusmobileapps.chefmate.ondevice.SwiftOnDeviceLanguageModel
import com.plusmobileapps.chefmate.releasenotes.WhatsNewService
import com.plusmobileapps.chefmate.review.InAppReviewService
import com.plusmobileapps.chefmate.root.DeepLink
import com.plusmobileapps.chefmate.root.RootBloc
import com.plusmobileapps.chefmate.screenshot.MacScreenshotApplicationComponent
import com.plusmobileapps.chefmate.toast.ToastService
import dev.zacsweers.metro.createGraph
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform
import kotlinx.coroutines.runBlocking

/**
 * Builds the native macOS app's graph and hands Swift the app-scoped services its hosts observe.
 * The macOS twin of the iOS `RootBlocProvider`: same name and members, so the SwiftUI screens both
 * apps compile can use either.
 */
object RootBlocProvider {
    /** The [ToastService] BLoCs enqueue onto. Set by [buildRootBloc], like everything below. */
    lateinit var toastService: ToastService
        private set

    lateinit var inAppReviewService: InAppReviewService
        private set

    lateinit var whatsNewService: WhatsNewService
        private set

    /** Whether this launch runs on fake, seeded data with no backend. */
    var isScreenshotMode: Boolean = false
        private set

    private val lifecycle = LifecycleRegistry()
    private val backDispatcher = BackDispatcher()

    /**
     * Resumes or pauses the BLoC tree as the app becomes active or inactive. Essenty's
     * `ApplicationLifecycle` does this on iOS but has no macOS version.
     */
    fun setActive(isActive: Boolean) = if (isActive) lifecycle.resume() else lifecycle.pause()

    /** Go → Back in the menu bar: true when a BLoC handled it. */
    fun back(): Boolean = backDispatcher.back()

    /** Hands Kotlin the Swift-side on-device language model. Call it before [buildRootBloc]. */
    fun registerOnDeviceTextGenerator(generator: OnDeviceTextGenerator) {
        AppleOnDeviceLanguageModel.delegate = SwiftOnDeviceLanguageModel(generator)
    }

    /**
     * Builds the app graph and the root BLoC. [screenshotMode] (the `-screenshotMode` launch
     * argument) swaps in [MacScreenshotApplicationComponent], in debug Kotlin binaries only.
     */
    @OptIn(ExperimentalNativeApi::class)
    fun buildRootBloc(deepLinkUrl: String?, screenshotMode: Boolean): RootBloc {
        isScreenshotMode = screenshotMode && Platform.isDebugBinary
        val graph: ApplicationComponent =
            if (isScreenshotMode) {
                createGraph<MacScreenshotApplicationComponent>().also { graph ->
                    runBlocking { graph.seed() }
                }
            } else {
                createGraph<MacApplicationComponent>()
            }
        toastService = graph.toastService
        inAppReviewService = graph.inAppReviewService
        whatsNewService = graph.whatsNewService
        return graph.rootBlocFactory.create(
            context =
                DefaultBlocContext(
                    componentContext =
                        DefaultComponentContext(lifecycle, backHandler = backDispatcher),
                ),
            deepLink = DeepLink.parse(deepLinkUrl),
        )
    }
}
