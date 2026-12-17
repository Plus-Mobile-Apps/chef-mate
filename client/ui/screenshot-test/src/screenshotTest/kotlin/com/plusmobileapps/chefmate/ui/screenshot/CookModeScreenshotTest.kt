package com.plusmobileapps.chefmate.ui.screenshot

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.plusmobileapps.chefmate.cook.impl.ui.CookModeTimerEditPreviewContent
import com.plusmobileapps.chefmate.cook.impl.ui.CookModeTimersMenuPreviewContent
import com.plusmobileapps.chefmate.cook.impl.ui.CookModeTimersPreviewContent
import com.plusmobileapps.chefmate.cook.impl.ui.CookModeTimersStepsPreviewContent
import com.plusmobileapps.chefmate.cook.impl.ui.previewCookBlocEmpty
import com.plusmobileapps.chefmate.cook.impl.ui.previewCookBlocLargeBoldText
import com.plusmobileapps.chefmate.cook.impl.ui.previewCookBlocLoading
import com.plusmobileapps.chefmate.cook.impl.ui.previewCookBlocLongTitle
import com.plusmobileapps.chefmate.cook.impl.ui.previewCookBlocMiseEnPlace
import com.plusmobileapps.chefmate.cook.impl.ui.previewCookBlocSections
import com.plusmobileapps.chefmate.cook.impl.ui.previewCookBlocSplit
import com.plusmobileapps.chefmate.cook.impl.ui.previewCookBlocSplitLargeBoldText
import com.plusmobileapps.chefmate.cook.impl.ui.previewCookBlocStacked
import com.plusmobileapps.chefmate.cook.impl.ui.previewCookBlocSteps
import com.plusmobileapps.chefmate.cook.impl.ui.previewCookBlocStepsDone
import com.plusmobileapps.chefmate.cook.impl.ui.previewCookBlocStepsVoice
import com.plusmobileapps.chefmate.cook.impl.ui.previewCookBlocWithAiChat
import com.plusmobileapps.chefmate.cook.impl.ui.previewCookBlocWithLockedAiChat
import com.plusmobileapps.chefmate.ui.Content
import com.plusmobileapps.chefmate.ui.theme.ChefMateTheme

// ── Phone portrait (360 × 1100 dp, COMPACT width → mobile layout) ──────────

@PreviewTest
@Preview(showBackground = true, heightDp = 1100)
@Composable
fun CookModePhonePortraitLightScreenshot() {
    ChefMateTheme { previewCookBlocStacked.Content() }
}

@PreviewTest
@Preview(showBackground = true, heightDp = 1100, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun CookModePhonePortraitDarkScreenshot() {
    ChefMateTheme(darkTheme = true) { previewCookBlocStacked.Content() }
}

// AI Chat feature flag on: the header shows the "Ask AI about this recipe" button.
@PreviewTest
@Preview(showBackground = true, heightDp = 1100)
@Composable
fun CookModeAiChatButtonScreenshot() {
    ChefMateTheme { previewCookBlocWithAiChat.Content() }
}

// Non-subscriber: the AI Chat button is still present but dimmed, since tapping it opens the
// ChefMate Premium upsell rather than the chat.
@PreviewTest
@Preview(showBackground = true, heightDp = 1100)
@Composable
fun CookModeAiChatButtonLockedScreenshot() {
    ChefMateTheme { previewCookBlocWithLockedAiChat.Content() }
}

@PreviewTest
@Preview(showBackground = true, heightDp = 1100)
@Composable
fun CookModeLoadingScreenshot() {
    ChefMateTheme { previewCookBlocLoading.Content() }
}

@PreviewTest
@Preview(showBackground = true, heightDp = 1100)
@Composable
fun CookModeEmptyScreenshot() {
    ChefMateTheme { previewCookBlocEmpty.Content() }
}

// Long-title regression for issue #149: header must ellipsis after two lines so the floating
// app bar doesn't grow and overlap the sticky section header.
@PreviewTest
@Preview(showBackground = true, heightDp = 1100)
@Composable
fun CookModeLongTitleScreenshot() {
    ChefMateTheme { previewCookBlocLongTitle.Content() }
}

// Grouped ingredients (issue #177): sub-section headers ("For the …:") render bold and are not
// crossable in the ingredients list.
@PreviewTest
@Preview(showBackground = true, heightDp = 1100)
@Composable
fun CookModeSectionsScreenshot() {
    ChefMateTheme { previewCookBlocSections.Content() }
}

// Split body on a phone (COMPACT width → tabbed SplitCompactLayout). Regression coverage for
// issue #317: the tabbed scroll content must run all the way down to the bottom-sheet peek without
// a clipped gap above it.
@PreviewTest
@Preview(showBackground = true, widthDp = 360, heightDp = 1100)
@Composable
fun CookModeSplitPhonePortraitLightScreenshot() {
    ChefMateTheme { previewCookBlocSplit.Content() }
}

@PreviewTest
@Preview(
    showBackground = true,
    widthDp = 360,
    heightDp = 1100,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun CookModeSplitPhonePortraitDarkScreenshot() {
    ChefMateTheme(darkTheme = true) { previewCookBlocSplit.Content() }
}

// ── Phone landscape (580 × 360 dp, COMPACT width → mobile layout, compact height) ──

@PreviewTest
@Preview(showBackground = true, widthDp = 580, heightDp = 360)
@Composable
fun CookModePhoneLandscapeLightScreenshot() {
    ChefMateTheme { previewCookBlocStacked.Content() }
}

@PreviewTest
@Preview(
    showBackground = true,
    widthDp = 580,
    heightDp = 360,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun CookModePhoneLandscapeDarkScreenshot() {
    ChefMateTheme(darkTheme = true) { previewCookBlocStacked.Content() }
}

// ── Tablet (800 × 1100 dp, MEDIUM width → tablet layout with split body) ───

@PreviewTest
@Preview(showBackground = true, widthDp = 800, heightDp = 1100)
@Composable
fun CookModeTabletLightScreenshot() {
    ChefMateTheme { previewCookBlocSplit.Content() }
}

@PreviewTest
@Preview(
    showBackground = true,
    widthDp = 800,
    heightDp = 1100,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun CookModeTabletDarkScreenshot() {
    ChefMateTheme(darkTheme = true) { previewCookBlocSplit.Content() }
}

// Reading options at their maximum: 1.75× bold ingredient and direction text, toolbar unchanged.
@PreviewTest
@Preview(showBackground = true, heightDp = 1100)
@Composable
fun CookModeLargeBoldTextScreenshot() {
    ChefMateTheme { previewCookBlocLargeBoldText.Content() }
}

@PreviewTest
@Preview(
    showBackground = true,
    widthDp = 800,
    heightDp = 1100,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun CookModeTabletLargeBoldTextDarkScreenshot() {
    ChefMateTheme(darkTheme = true) { previewCookBlocSplitLargeBoldText.Content() }
}

// ── Tablet/large phone landscape (1000 × 460 dp, EXPANDED width, compact height) ──
// Regression coverage for issue #155: the split body must not double-pad horizontally
// when the floating header container also handles insets. Screenshot rendering doesn't
// inject real display-cutout insets, so these lock in the no-cutout baseline for the
// landscape layouts that exhibited the bug.

@PreviewTest
@Preview(showBackground = true, widthDp = 1000, heightDp = 460)
@Composable
fun CookModeSplitLandscapeLightScreenshot() {
    ChefMateTheme { previewCookBlocSplit.Content() }
}

@PreviewTest
@Preview(
    showBackground = true,
    widthDp = 1000,
    heightDp = 460,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun CookModeSplitLandscapeDarkScreenshot() {
    ChefMateTheme(darkTheme = true) { previewCookBlocSplit.Content() }
}

@PreviewTest
@Preview(showBackground = true, widthDp = 1000, heightDp = 460)
@Composable
fun CookModeStackedLandscapeWideScreenshot() {
    ChefMateTheme { previewCookBlocStacked.Content() }
}

// ── Step timers ─────────────────────────────────────────────────────────────
// Durations in steps become timer chips; the timers (one running, one from another recipe, one
// paused, one done) sit behind a floating button in the bottom-right corner showing the one done.
// Its menu and edit dialog are popups, which don't render here, so they're shot on their own.

@PreviewTest
@Preview(showBackground = true, heightDp = 900)
@Composable
fun CookModeTimersPhoneScreenshot() {
    CookModeTimersPreviewContent()
}

@PreviewTest
@Preview(showBackground = true, heightDp = 900, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun CookModeTimersPhoneDarkScreenshot() {
    CookModeTimersPreviewContent(darkTheme = true)
}

@PreviewTest
@Preview(showBackground = true, widthDp = 1000, heightDp = 700)
@Composable
fun CookModeTimersTabletScreenshot() {
    CookModeTimersPreviewContent()
}

@PreviewTest
@Preview(showBackground = true, heightDp = 1100)
@Composable
fun CookModeTimersStepsPhoneScreenshot() {
    CookModeTimersStepsPreviewContent()
}

@PreviewTest
@Preview(showBackground = true)
@Composable
fun CookModeTimersMenuScreenshot() {
    CookModeTimersMenuPreviewContent()
}

@PreviewTest
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun CookModeTimersMenuDarkScreenshot() {
    CookModeTimersMenuPreviewContent(darkTheme = true)
}

@PreviewTest
@Preview(showBackground = true)
@Composable
fun CookModeTimerEditScreenshot() {
    CookModeTimerEditPreviewContent()
}

// ── Guided walkthrough (step-by-step layout) ──────────────────────────────
// Step 3 of 5: every step in a list with the current one highlighted in big text, and the
// ingredients it mentions (one struck out) inline on phones or in a side panel on tablets.

@PreviewTest
@Preview(showBackground = true, heightDp = 1100)
@Composable
fun CookModeStepsPhoneLightScreenshot() {
    ChefMateTheme { previewCookBlocSteps.Content() }
}

@PreviewTest
@Preview(showBackground = true, heightDp = 1100, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun CookModeStepsPhoneDarkScreenshot() {
    ChefMateTheme(darkTheme = true) { previewCookBlocSteps.Content() }
}

@PreviewTest
@Preview(showBackground = true, widthDp = 800, heightDp = 1100)
@Composable
fun CookModeStepsTabletScreenshot() {
    ChefMateTheme { previewCookBlocSteps.Content() }
}

@PreviewTest
@Preview(showBackground = true, widthDp = 580, heightDp = 360)
@Composable
fun CookModeStepsPhoneLandscapeScreenshot() {
    ChefMateTheme { previewCookBlocSteps.Content() }
}

// Voice control on: the microphone toggle in the Back/Next bar is filled while listening.
@PreviewTest
@Preview(showBackground = true, heightDp = 1100)
@Composable
fun CookModeStepsVoiceControlScreenshot() {
    ChefMateTheme { previewCookBlocStepsVoice.Content() }
}

// Mise en place: the ingredients one at a time before the first step, with the steps using each.
@PreviewTest
@Preview(showBackground = true, heightDp = 1100)
@Composable
fun CookModeMiseEnPlacePhoneLightScreenshot() {
    ChefMateTheme { previewCookBlocMiseEnPlace.Content() }
}

@PreviewTest
@Preview(showBackground = true, heightDp = 1100, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun CookModeMiseEnPlacePhoneDarkScreenshot() {
    ChefMateTheme(darkTheme = true) { previewCookBlocMiseEnPlace.Content() }
}

@PreviewTest
@Preview(showBackground = true, widthDp = 800, heightDp = 1100)
@Composable
fun CookModeMiseEnPlaceTabletScreenshot() {
    ChefMateTheme { previewCookBlocMiseEnPlace.Content() }
}

// Past the last step: the Done screen offers a rating, a note and Finish.
@PreviewTest
@Preview(showBackground = true, heightDp = 1100)
@Composable
fun CookModeStepsDoneLightScreenshot() {
    ChefMateTheme { previewCookBlocStepsDone.Content() }
}

@PreviewTest
@Preview(showBackground = true, heightDp = 1100, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun CookModeStepsDoneDarkScreenshot() {
    ChefMateTheme(darkTheme = true) { previewCookBlocStepsDone.Content() }
}
