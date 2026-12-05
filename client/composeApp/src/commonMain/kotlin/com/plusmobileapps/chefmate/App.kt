package com.plusmobileapps.chefmate

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.network.ktor3.KtorNetworkFetcherFactory
import com.plusmobileapps.chefmate.releasenotes.WhatsNewService
import com.plusmobileapps.chefmate.releasenotes.ui.WhatsNewHost
import com.plusmobileapps.chefmate.review.InAppReviewHost
import com.plusmobileapps.chefmate.review.InAppReviewService
import com.plusmobileapps.chefmate.root.RootBloc
import com.plusmobileapps.chefmate.root.RootScreen
import com.plusmobileapps.chefmate.toast.ToastScaffold
import com.plusmobileapps.chefmate.toast.ToastService
import com.plusmobileapps.chefmate.ui.theme.ChefMateTheme

@Composable
fun App(
    rootBloc: RootBloc,
    toastService: ToastService,
    inAppReviewService: InAppReviewService,
    whatsNewService: WhatsNewService,
    modifier: Modifier = Modifier,
) {
    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context).components { add(KtorNetworkFetcherFactory()) }.build()
    }
    ToastScaffold(toastService = toastService) { RootScreen(rootBloc, modifier) }
    InAppReviewHost(inAppReviewService)
    ChefMateTheme { WhatsNewHost(whatsNewService) }
}
