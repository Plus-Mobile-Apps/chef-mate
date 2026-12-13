package com.plusmobileapps.chefmate.ui.screenshot

import android.content.res.Configuration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.plusmobileapps.chefmate.recipe.core.scan.ScanRecipeBloc
import com.plusmobileapps.chefmate.recipe.core.scan.ScanRecipePreviewContent
import com.plusmobileapps.chefmate.recipe.core.scan.previewScanRecipeEmptyModel
import com.plusmobileapps.chefmate.recipe.core.scan.previewScanRecipeErrorModel
import com.plusmobileapps.chefmate.recipe.core.scan.previewScanRecipeExtractingModel
import com.plusmobileapps.chefmate.recipe.core.scan.previewScanRecipePhotosModel
import com.plusmobileapps.chefmate.ui.theme.ChefMateTheme

// Thumbnails render as placeholder surfaces (previews carry no decodable image bytes), which is
// enough to pin the carousel, selection ring, page badges and the cover-photo affordances.
@Composable
private fun ScanRecipeScreenshot(
    model: ScanRecipeBloc.Model,
    darkTheme: Boolean = false,
    hasCamera: Boolean = true,
) {
    ChefMateTheme(darkTheme = darkTheme) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            ScanRecipePreviewContent(model = model, hasCamera = hasCamera)
        }
    }
}

@PreviewTest
@Preview(showBackground = true, heightDp = 800)
@Composable
fun ScanRecipeEmptyLightScreenshot() {
    ScanRecipeScreenshot(previewScanRecipeEmptyModel)
}

@PreviewTest
@Preview(showBackground = true, heightDp = 800, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun ScanRecipeEmptyDarkScreenshot() {
    ScanRecipeScreenshot(previewScanRecipeEmptyModel, darkTheme = true)
}

/** No camera (desktop / simulator): only the photo picker is offered. */
@PreviewTest
@Preview(showBackground = true, heightDp = 800)
@Composable
fun ScanRecipeEmptyNoCameraScreenshot() {
    ScanRecipeScreenshot(previewScanRecipeEmptyModel, hasCamera = false)
}

@PreviewTest
@Preview(showBackground = true, heightDp = 800)
@Composable
fun ScanRecipePhotosLightScreenshot() {
    ScanRecipeScreenshot(previewScanRecipePhotosModel)
}

@PreviewTest
@Preview(showBackground = true, heightDp = 800, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun ScanRecipePhotosDarkScreenshot() {
    ScanRecipeScreenshot(previewScanRecipePhotosModel, darkTheme = true)
}

@PreviewTest
@Preview(showBackground = true, heightDp = 800)
@Composable
fun ScanRecipeExtractingScreenshot() {
    ScanRecipeScreenshot(previewScanRecipeExtractingModel)
}

@PreviewTest
@Preview(showBackground = true, heightDp = 800)
@Composable
fun ScanRecipeErrorScreenshot() {
    ScanRecipeScreenshot(previewScanRecipeErrorModel)
}
