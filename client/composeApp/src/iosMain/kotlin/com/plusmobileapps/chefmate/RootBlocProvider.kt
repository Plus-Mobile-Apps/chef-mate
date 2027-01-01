package com.plusmobileapps.chefmate

import com.arkivanov.decompose.ComponentContext
import com.plusmobileapps.chefmate.aichat.impl.AppleOnDeviceLanguageModel
import com.plusmobileapps.chefmate.di.IosAppGraph
import com.plusmobileapps.chefmate.di.IosApplicationComponent
import com.plusmobileapps.chefmate.ondevice.OnDeviceTextGenerator
import com.plusmobileapps.chefmate.ondevice.SwiftOnDeviceLanguageModel
import com.plusmobileapps.chefmate.releasenotes.WhatsNewService
import com.plusmobileapps.chefmate.review.InAppReviewService
import com.plusmobileapps.chefmate.root.DeepLink
import com.plusmobileapps.chefmate.root.RootBloc
import com.plusmobileapps.chefmate.screenshot.IosScreenshotApplicationComponent
import com.plusmobileapps.chefmate.toast.ToastService
import dev.zacsweers.metro.createGraphFactory
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform
import kotlinx.coroutines.runBlocking
import platform.UIKit.UIApplication

object RootBlocProvider {
    /**
     * The app-scoped [ToastService] from the same graph that built the [RootBloc]. Set by
     * [buildRootBloc] (always called before the UI is created) and read by [MainViewController] so
     * the toast host observes the very instance BLoCs enqueue onto. Threaded this way to avoid
     * widening the Swift glue signatures.
     */
    lateinit var toastService: ToastService
        private set

    /**
     * The app-scoped [InAppReviewService], threaded to [MainViewController] the same way as
     * [toastService] so the review host observes the instance ViewModels report milestones to.
     */
    lateinit var inAppReviewService: InAppReviewService
        private set

    /**
     * The app-scoped [WhatsNewService], threaded the same way so the What's New host (Compose or
     * the SwiftUI shell's) observes the instance the root BLoC checks on launch.
     */
    lateinit var whatsNewService: WhatsNewService
        private set

    /**
     * Bridge that serves grocery data to the watch companion and applies its actions over
     * WatchConnectivity — the phone is the source of truth; the watch holds no Kotlin/Supabase. Set
     * by [buildRootBloc] (always called before the UI is created) and read by the Swift
     * `WatchDataSender`.
     */
    lateinit var watchDataBridge: WatchDataBridge
        private set

    /**
     * Feeds Cook Mode timers to the Swift `CookTimerLiveActivityManager` (Live Activity / Dynamic
     * Island). Set by [buildRootBloc].
     */
    lateinit var cookTimerBridge: CookTimerBridge
        private set

    /**
     * Non-throwing view of [cookTimerBridge] for the Cook Mode alarm intents (Stop, +1 min), which
     * can background-launch the app. Null until [buildRootBloc] has run.
     */
    val cookTimerBridgeOrNull: CookTimerBridge?
        get() = if (::cookTimerBridge.isInitialized) cookTimerBridge else null

    /**
     * Non-throwing view of [watchDataBridge] for callers that may run before the graph is built —
     * e.g. the Siri "add grocery item" App Intent, which can background-launch the app. Null until
     * [buildRootBloc] has run; reading [watchDataBridge] directly in that window would crash.
     */
    val watchDataBridgeOrNull: WatchDataBridge?
        get() = if (::watchDataBridge.isInitialized) watchDataBridge else null

    /**
     * Whether Swift should launch the native SwiftUI shell (the default) instead of the legacy
     * Compose UI (the Settings → Use legacy UI toggle,
     * [com.plusmobileapps.chefmate.settings.BetaPreferences.isLegacyUiEnabled]). Snapshotted once
     * by [buildRootBloc], so the shell never swaps mid-session; a change lands on the next cold
     * start.
     */
    var useSwiftUiRedesign: Boolean = false
        private set

    /**
     * Whether this launch runs in screenshot mode: fake, seeded data and no backend, for the
     * fastlane `snapshot` UI tests. Set by [buildRootBloc]; Swift reads it to skip side effects
     * that don't belong in a screenshot run (crash reporting, Siri shortcut indexing).
     */
    var isScreenshotMode: Boolean = false
        private set

    /**
     * Hands Kotlin the Swift-side on-device language model (Apple Foundation Models), used e.g. to
     * work out which ingredients each cook mode step needs. Call it before [buildRootBloc]; without
     * it the app falls back to the cloud model or to plain word matching.
     */
    fun registerOnDeviceTextGenerator(generator: OnDeviceTextGenerator) {
        AppleOnDeviceLanguageModel.delegate = SwiftOnDeviceLanguageModel(generator)
    }

    /**
     * Builds the app graph and the root BLoC.
     *
     * [screenshotMode] (the `-screenshotMode` launch argument) swaps in
     * [IosScreenshotApplicationComponent]. It is honored only in debug Kotlin binaries, so a
     * release build always runs against the real graph whatever it is launched with.
     */
    @OptIn(ExperimentalNativeApi::class)
    fun buildRootBloc(
        componentContext: ComponentContext,
        application: UIApplication,
        deepLinkUrl: String? = null,
        screenshotMode: Boolean = false,
    ): RootBloc {
        isScreenshotMode = screenshotMode && Platform.isDebugBinary
        val applicationComponent: IosAppGraph =
            if (isScreenshotMode) {
                createGraphFactory<IosScreenshotApplicationComponent.Factory>()
                    .create(application)
                    // Seeding only touches the in-memory database and fakes, so blocking launch
                    // for it is quick, and the first frame is already populated.
                    .also { graph -> runBlocking { graph.seed() } }
            } else {
                createGraphFactory<IosApplicationComponent.Factory>().create(application)
            }
        toastService = applicationComponent.toastService
        inAppReviewService = applicationComponent.inAppReviewService
        whatsNewService = applicationComponent.whatsNewService
        watchDataBridge = applicationComponent.watchDataBridge
        cookTimerBridge = applicationComponent.cookTimerBridge
        useSwiftUiRedesign = !applicationComponent.betaPreferences.isLegacyUiEnabled.value
        return applicationComponent.rootBlocFactory.create(
            context = DefaultBlocContext(componentContext = componentContext),
            deepLink = DeepLink.parse(deepLinkUrl),
        )
    }
}
