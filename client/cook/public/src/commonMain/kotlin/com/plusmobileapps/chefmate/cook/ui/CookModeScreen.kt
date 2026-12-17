@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.plusmobileapps.chefmate.cook.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.ViewWeek
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberStandardBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import chefmate.client.cook.public.generated.resources.Res
import chefmate.client.cook.public.generated.resources.cook_mode_ai_chat
import chefmate.client.cook.public.generated.resources.cook_mode_ai_chat_premium
import chefmate.client.cook.public.generated.resources.cook_mode_allow_screen_off
import chefmate.client.cook.public.generated.resources.cook_mode_bold_text
import chefmate.client.cook.public.generated.resources.cook_mode_directions
import chefmate.client.cook.public.generated.resources.cook_mode_finish
import chefmate.client.cook.public.generated.resources.cook_mode_finish_cancel_button
import chefmate.client.cook.public.generated.resources.cook_mode_finish_confirm_button
import chefmate.client.cook.public.generated.resources.cook_mode_finish_confirm_message
import chefmate.client.cook.public.generated.resources.cook_mode_finish_confirm_title
import chefmate.client.cook.public.generated.resources.cook_mode_ingredients
import chefmate.client.cook.public.generated.resources.cook_mode_keep_screen_on
import chefmate.client.cook.public.generated.resources.cook_mode_keep_screen_on_onboarding
import chefmate.client.cook.public.generated.resources.cook_mode_layout
import chefmate.client.cook.public.generated.resources.cook_mode_layout_onboarding
import chefmate.client.cook.public.generated.resources.cook_mode_layout_split
import chefmate.client.cook.public.generated.resources.cook_mode_layout_stacked
import chefmate.client.cook.public.generated.resources.cook_mode_layout_steps
import chefmate.client.cook.public.generated.resources.cook_mode_loading
import chefmate.client.cook.public.generated.resources.cook_mode_more_options
import chefmate.client.cook.public.generated.resources.cook_mode_no_active_recipe
import chefmate.client.cook.public.generated.resources.cook_mode_scale_ingredients
import chefmate.client.cook.public.generated.resources.cook_mode_text_larger
import chefmate.client.cook.public.generated.resources.cook_mode_text_size
import chefmate.client.cook.public.generated.resources.cook_mode_text_smaller
import chefmate.client.cook.public.generated.resources.cook_mode_view_recipe
import chefmate.client.cook.public.generated.resources.cook_mode_whats_cooking
import com.plusmobileapps.chefmate.cook.CookModeBloc
import com.plusmobileapps.chefmate.cook.WhatsCookingBloc
import com.plusmobileapps.chefmate.cook.timer.CookTimer
import com.plusmobileapps.chefmate.di.CoachMarkId
import com.plusmobileapps.chefmate.recipe.data.IngredientScaler
import com.plusmobileapps.chefmate.recipe.data.IngredientSection
import com.plusmobileapps.chefmate.subscription.ui.PremiumLockedIcon
import com.plusmobileapps.chefmate.subscription.ui.PremiumRequiredDialog
import com.plusmobileapps.chefmate.text.FixedString
import com.plusmobileapps.chefmate.text.TextData
import com.plusmobileapps.chefmate.text.asTextData
import com.plusmobileapps.chefmate.ui.KeepScreenOn
import com.plusmobileapps.chefmate.ui.components.PlusDialog
import com.plusmobileapps.chefmate.ui.components.PlusHeaderContainer
import com.plusmobileapps.chefmate.ui.components.PlusHeaderData
import com.plusmobileapps.chefmate.ui.components.PlusLoadingIndicator
import com.plusmobileapps.chefmate.ui.components.PlusOnboardingTooltip
import com.plusmobileapps.chefmate.ui.components.PlusTooltipPlacement
import com.plusmobileapps.chefmate.ui.components.WindowSizeClass
import com.plusmobileapps.chefmate.ui.stableWindowInsets
import com.plusmobileapps.chefmate.ui.text.parseListLine
import com.plusmobileapps.chefmate.ui.text.toDisplayAnnotatedString
import com.plusmobileapps.chefmate.ui.theme.ChefMateTheme
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun CookModeScreen(bloc: CookModeBloc, modifier: Modifier = Modifier) {
    val state by bloc.state.collectAsState()
    if (state.keepScreenOn) {
        KeepScreenOn()
    }
    // Upsell shown when a non-subscriber taps the AI chat button.
    if (state.showPremiumRequiredDialog) {
        PremiumRequiredDialog(onDismiss = bloc::onPremiumRequiredDismissed)
    }
    // Ingredient scale multiplier for the active recipe. Owned by the BLoC so it persists per
    // recipe
    // across Cook Mode / recipe detail; the header control and body both read it from state.
    val ingredientScale = state.ingredientScale

    Surface(
        modifier = modifier.fillMaxSize().testTag(CookModeTestTags.SCREEN),
        color = MaterialTheme.colorScheme.background,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val windowSizeClass =
                when {
                    maxWidth < 600.dp -> WindowSizeClass.COMPACT
                    maxWidth < 840.dp -> WindowSizeClass.MEDIUM
                    else -> WindowSizeClass.EXPANDED
                }
            val isCompactHeight = maxHeight < 480.dp
            if (windowSizeClass == WindowSizeClass.COMPACT) {
                CookModeMobileLayout(
                    bloc = bloc,
                    state = state,
                    windowSizeClass = windowSizeClass,
                    scale = ingredientScale,
                    onScaleChange = bloc::onScaleChanged,
                )
            } else {
                CookModeTabletLayout(
                    bloc = bloc,
                    state = state,
                    windowSizeClass = windowSizeClass,
                    isCompactHeight = isCompactHeight,
                    scale = ingredientScale,
                    onScaleChange = bloc::onScaleChanged,
                )
            }
        }
    }
}

/**
 * Header dropdown that multiplies every ingredient amount in the active recipe by the chosen factor
 * (½× through 4×). Placed in the top-bar so it applies uniformly across Cook Mode's stacked, split,
 * and tabbed layouts.
 */
@Composable
private fun CookModeScaleButton(scale: Double, onScaleChange: (Double) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    TextButton(onClick = { expanded = true }) {
        Text(IngredientScaler.label(scale))
        Icon(
            imageVector = Icons.Default.ArrowDropDown,
            contentDescription = stringResource(Res.string.cook_mode_scale_ingredients),
        )
    }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        IngredientScaler.DEFAULT_FACTORS.forEach { option ->
            DropdownMenuItem(
                text = { Text(IngredientScaler.label(option)) },
                trailingIcon = {
                    if (option == scale) {
                        Icon(imageVector = Icons.Default.Check, contentDescription = null)
                    }
                },
                onClick = {
                    expanded = false
                    onScaleChange(option)
                },
            )
        }
    }
}

/**
 * Wraps a header control in a first-run coach mark that points up at it (the cook-mode header sits
 * at the top of the screen). The bubble only shows while [id] is the shared controller's active
 * mark.
 */
@Composable
private fun CookModeCoachMark(
    id: String,
    text: TextData,
    activeCoachMark: String?,
    onDismiss: (String) -> Unit,
    anchor: @Composable () -> Unit,
) {
    PlusOnboardingTooltip(
        text = text,
        visible = activeCoachMark == id,
        onDismiss = { onDismiss(id) },
        placement = PlusTooltipPlacement.BELOW,
        anchor = anchor,
    )
}

/**
 * Header control that opens the AI chat grounded in the active recipe. Rendered only when the AI
 * Chat feature flag is on (via [visible]); nothing is emitted otherwise.
 *
 * Without [subscribed] the control stays tappable but dimmed — the click opens the premium upsell
 * rather than the chat, so disabling it would be misleading.
 */
@Composable
private fun CookModeAiChatButton(visible: Boolean, subscribed: Boolean, onClick: () -> Unit) {
    if (!visible) return
    IconButton(onClick = onClick) {
        if (subscribed) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = stringResource(Res.string.cook_mode_ai_chat),
            )
        } else {
            PremiumLockedIcon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = stringResource(Res.string.cook_mode_ai_chat_premium),
            )
        }
    }
}

/** What each layout is called in the layout picker, phrased as the action of switching to it. */
internal val CookModeBloc.LayoutMode.label: StringResource
    get() =
        when (this) {
            CookModeBloc.LayoutMode.Split -> Res.string.cook_mode_layout_split
            CookModeBloc.LayoutMode.Stacked -> Res.string.cook_mode_layout_stacked
            CookModeBloc.LayoutMode.Steps -> Res.string.cook_mode_layout_steps
        }

internal val CookModeBloc.LayoutMode.icon: ImageVector
    get() =
        when (this) {
            CookModeBloc.LayoutMode.Split -> Icons.Default.ViewWeek
            CookModeBloc.LayoutMode.Stacked -> Icons.Default.ViewAgenda
            CookModeBloc.LayoutMode.Steps -> Icons.Default.ViewCarousel
        }

/**
 * Header control that picks the body layout: split, stacked, or the step-by-step walkthrough. The
 * button shows the current layout's icon; the menu lists the other two.
 */
@Composable
private fun CookModeLayoutButton(
    layoutMode: CookModeBloc.LayoutMode,
    layoutModes: List<CookModeBloc.LayoutMode>,
    onLayoutModeSelected: (CookModeBloc.LayoutMode) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier.testTag(CookModeTestTags.LAYOUT_MENU),
        ) {
            Icon(
                imageVector = layoutMode.icon,
                contentDescription = stringResource(Res.string.cook_mode_layout),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            layoutModes
                .filter { it != layoutMode }
                .forEach { mode ->
                    DropdownMenuItem(
                        text = { Text(stringResource(mode.label)) },
                        leadingIcon = { Icon(imageVector = mode.icon, contentDescription = null) },
                        onClick = {
                            expanded = false
                            onLayoutModeSelected(mode)
                        },
                    )
                }
        }
    }
}

/**
 * Check-mark control that ends cook mode. Tapping it opens a confirmation dialog first; confirming
 * runs [onFinish], which clears every recipe from cook mode and closes the screen.
 */
@Composable
private fun CookModeFinishButton(onFinish: () -> Unit) {
    var showConfirm by remember { mutableStateOf(false) }
    IconButton(onClick = { showConfirm = true }) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = stringResource(Res.string.cook_mode_finish),
        )
    }
    if (showConfirm) {
        PlusDialog(
            title = Res.string.cook_mode_finish_confirm_title.asTextData(),
            message = Res.string.cook_mode_finish_confirm_message.asTextData(),
            confirmButtonText = Res.string.cook_mode_finish_confirm_button.asTextData(),
            dismissButtonText = Res.string.cook_mode_finish_cancel_button.asTextData(),
            onConfirmClick = {
                showConfirm = false
                onFinish()
            },
            onDismissRequest = { showConfirm = false },
        )
    }
}

@Composable
private fun CookModeTabletLayout(
    bloc: CookModeBloc,
    state: CookModeBloc.Model,
    windowSizeClass: WindowSizeClass,
    isCompactHeight: Boolean,
    scale: Double,
    onScaleChange: (Double) -> Unit,
) {
    var showWhatsCooking by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        PlusHeaderContainer(
            data =
                PlusHeaderData.Modal(
                    title = FixedString(state.activeRecipe?.title.orEmpty()),
                    onCloseClick = bloc::onCloseClicked,
                    trailingAccessory =
                        PlusHeaderData.TrailingAccessory.Custom {
                            if (isCompactHeight) {
                                IconButton(onClick = { showWhatsCooking = true }) {
                                    Icon(
                                        imageVector = Icons.Default.Restaurant,
                                        contentDescription =
                                            stringResource(Res.string.cook_mode_whats_cooking),
                                    )
                                }
                            }
                            if (state.activeRecipe != null) {
                                IconButton(onClick = bloc::onViewRecipeClicked) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                        contentDescription =
                                            stringResource(Res.string.cook_mode_view_recipe),
                                    )
                                }
                            }
                            CookModeAiChatButton(
                                visible = state.showAiChat,
                                subscribed = state.isSubscribed,
                                onClick = bloc::onAiChatClicked,
                            )
                            CookModeScaleButton(scale = scale, onScaleChange = onScaleChange)
                            CookModeTextOptionsButton(bloc = bloc, state = state)
                            CookModeCoachMark(
                                id = CoachMarkId.COOK_MODE_KEEP_SCREEN_ON,
                                text = Res.string.cook_mode_keep_screen_on_onboarding.asTextData(),
                                activeCoachMark = state.activeCoachMark,
                                onDismiss = bloc::onCoachMarkDismissed,
                            ) {
                                IconButton(onClick = bloc::onKeepScreenOnToggled) {
                                    Icon(
                                        imageVector =
                                            if (state.keepScreenOn) Icons.Default.Visibility
                                            else Icons.Default.VisibilityOff,
                                        contentDescription =
                                            stringResource(
                                                if (state.keepScreenOn)
                                                    Res.string.cook_mode_allow_screen_off
                                                else Res.string.cook_mode_keep_screen_on,
                                            ),
                                    )
                                }
                            }
                            CookModeCoachMark(
                                id = CoachMarkId.COOK_MODE_LAYOUT,
                                text = Res.string.cook_mode_layout_onboarding.asTextData(),
                                activeCoachMark = state.activeCoachMark,
                                onDismiss = bloc::onCoachMarkDismissed,
                            ) {
                                CookModeLayoutButton(
                                    layoutMode = state.layoutMode,
                                    layoutModes = state.layoutModes,
                                    onLayoutModeSelected = bloc::onLayoutModeSelected,
                                )
                            }
                            CookModeFinishButton(onFinish = bloc::onFinishClicked)
                        },
                ),
            modifier = Modifier.fillMaxSize(),
            floatingHeader = true,
            headerContainerAlpha = 0.85f,
            centerAlignTitle = true,
            applyContentInsets = false,
            scrollEnabled = false,
            maxContentWidth = Dp.Unspecified,
        ) {
            CookModeBody(
                bloc = bloc,
                state = state,
                windowSizeClass = windowSizeClass,
                scale = scale,
                textStyle = CookTextStyle(state.textScale, state.boldText),
                bottomReserve = if (isCompactHeight) 0.dp else BottomBarReserve,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (!isCompactHeight) {
            CookModeBottomBar(
                chips = state.activeSessions,
                timers = state.timers,
                activeRecipeId = state.activeRecipe?.id,
                onWhatsCookingClicked = { showWhatsCooking = true },
                onChipClicked = bloc::onRecipeChipClicked,
                onTimerClicked = bloc::onTimerClicked,
                onTimerDismissed = bloc::onTimerDismissed,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    if (showWhatsCooking) {
        WhatsCookingModalSheet(
            bloc = bloc.whatsCookingBloc,
            onDismiss = { showWhatsCooking = false },
        )
    }
}

@Composable
private fun WhatsCookingModalSheet(bloc: WhatsCookingBloc, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        dragHandle = {
            val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(statusBarTop))
                BottomSheetDefaults.DragHandle()
            }
        },
    ) {
        WhatsCookingScreen(
            bloc = bloc,
            onClose = onDismiss,
            onRecipeSelected = onDismiss,
            modifier = Modifier.padding(bottom = navBarBottom),
        )
    }
}

@Composable
private fun CookModeMobileLayout(
    bloc: CookModeBloc,
    state: CookModeBloc.Model,
    windowSizeClass: WindowSizeClass,
    scale: Double,
    onScaleChange: (Double) -> Unit,
) {
    val sheetState = rememberStandardBottomSheetState(initialValue = SheetValue.PartiallyExpanded)
    val scaffoldState = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)
    val scope = rememberCoroutineScope()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val gestureBottom = WindowInsets.systemGestures.asPaddingValues().calculateBottomPadding()
    // Reserve enough at the bottom that interactive sheet content sits clear of the gesture-nav
    // strip on devices using gesture nav (where navigationBars inset is ~0).
    val safeBottom = maxOf(navBarBottom, gestureBottom)
    val peekHeight = MobilePeekHeight + safeBottom

    BottomSheetScaffold(
        scaffoldState = scaffoldState,
        sheetPeekHeight = peekHeight,
        sheetContent = {
            CookingPeekRow(
                title = state.activeRecipe?.title,
                timers = state.timers,
                activeRecipeId = state.activeRecipe?.id,
                onIconClicked = { scope.launch { sheetState.expand() } },
                onTimerClicked = bloc::onTimerClicked,
                onTimerDismissed = bloc::onTimerDismissed,
            )
            HorizontalDivider()
            WhatsCookingScreen(
                bloc = bloc.whatsCookingBloc,
                onClose = { scope.launch { sheetState.partialExpand() } },
                onRecipeSelected = { scope.launch { sheetState.partialExpand() } },
                modifier = Modifier.padding(bottom = safeBottom),
            )
        },
    ) { bodyPadding ->
        // Don't shrink the body by the sheet peek — let the scrolling content run all the way down
        // behind the opaque sheet, and reserve the peek as scroll padding instead so the last item
        // clears the sheet without an empty band above it.
        Box(modifier = Modifier.fillMaxSize()) {
            PlusHeaderContainer(
                data =
                    PlusHeaderData.Modal(
                        title = FixedString(state.activeRecipe?.title.orEmpty()),
                        onCloseClick = bloc::onCloseClicked,
                        trailingAccessory =
                            PlusHeaderData.TrailingAccessory.Custom {
                                // Phone widths can't fit every control, so everything but Finish
                                // collapses behind an overflow menu, which sits last. The coach
                                // marks anchor on the overflow button since that's where those
                                // controls now live.
                                CookModeFinishButton(onFinish = bloc::onFinishClicked)
                                CookModeCoachMark(
                                    id = CoachMarkId.COOK_MODE_KEEP_SCREEN_ON,
                                    text =
                                        Res.string.cook_mode_keep_screen_on_onboarding.asTextData(),
                                    activeCoachMark = state.activeCoachMark,
                                    onDismiss = bloc::onCoachMarkDismissed,
                                ) {
                                    CookModeCoachMark(
                                        id = CoachMarkId.COOK_MODE_LAYOUT,
                                        text = Res.string.cook_mode_layout_onboarding.asTextData(),
                                        activeCoachMark = state.activeCoachMark,
                                        onDismiss = bloc::onCoachMarkDismissed,
                                    ) {
                                        CookModeOverflowMenu(
                                            bloc = bloc,
                                            state = state,
                                            scale = scale,
                                            onScaleChange = onScaleChange,
                                        )
                                    }
                                }
                            },
                    ),
                modifier = Modifier.fillMaxSize(),
                floatingHeader = true,
                headerContainerAlpha = 0.85f,
                centerAlignTitle = true,
                applyContentInsets = false,
                scrollEnabled = false,
                maxContentWidth = Dp.Unspecified,
            ) {
                CookModeBody(
                    bloc = bloc,
                    state = state,
                    windowSizeClass = windowSizeClass,
                    scale = scale,
                    textStyle = CookTextStyle(state.textScale, state.boldText),
                    bottomReserve = bodyPadding.calculateBottomPadding(),
                    // The sheet peek already sits above the nav bar and covers it, so don't add the
                    // bottom system inset on top of the reserve — that's what left the clipped gap.
                    applyBottomInset = false,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/**
 * Compact-width overflow menu holding every Cook Mode header control except Finish: view recipe
 * (when a recipe is active), AI chat (when flagged on), ingredient scaling, keep-screen-on, and the
 * layout toggle. Picking "Scale" swaps the menu's items for the scale factors rather than opening a
 * nested menu.
 */
@Composable
private fun CookModeOverflowMenu(
    bloc: CookModeBloc,
    state: CookModeBloc.Model,
    scale: Double,
    onScaleChange: (Double) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var showScaleOptions by remember { mutableStateOf(false) }
    val dismiss = {
        expanded = false
        showScaleOptions = false
    }
    Box {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier.testTag(CookModeTestTags.LAYOUT_MENU),
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = stringResource(Res.string.cook_mode_more_options),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = dismiss) {
            if (showScaleOptions) {
                IngredientScaler.DEFAULT_FACTORS.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(IngredientScaler.label(option)) },
                        trailingIcon = {
                            if (option == scale) {
                                Icon(imageVector = Icons.Default.Check, contentDescription = null)
                            }
                        },
                        onClick = {
                            dismiss()
                            onScaleChange(option)
                        },
                    )
                }
                return@DropdownMenu
            }
            if (state.activeRecipe != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.cook_mode_view_recipe)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                        )
                    },
                    onClick = {
                        dismiss()
                        bloc.onViewRecipeClicked()
                    },
                )
            }
            if (state.showAiChat) {
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.cook_mode_ai_chat)) },
                    leadingIcon = {
                        if (state.isSubscribed) {
                            Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null)
                        } else {
                            PremiumLockedIcon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription =
                                    stringResource(Res.string.cook_mode_ai_chat_premium),
                            )
                        }
                    },
                    onClick = {
                        dismiss()
                        bloc.onAiChatClicked()
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.cook_mode_scale_ingredients)) },
                leadingIcon = {
                    Icon(imageVector = Icons.Default.Scale, contentDescription = null)
                },
                trailingIcon = { Text(IngredientScaler.label(scale)) },
                onClick = { showScaleOptions = true },
            )
            CookModeTextOptions(bloc = bloc, state = state)
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(
                            if (state.keepScreenOn) Res.string.cook_mode_allow_screen_off
                            else Res.string.cook_mode_keep_screen_on,
                        ),
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector =
                            if (state.keepScreenOn) Icons.Default.Visibility
                            else Icons.Default.VisibilityOff,
                        contentDescription = null,
                    )
                },
                onClick = {
                    dismiss()
                    bloc.onKeepScreenOnToggled()
                },
            )
            state.layoutModes
                .filter { it != state.layoutMode }
                .forEach { mode ->
                    DropdownMenuItem(
                        text = { Text(stringResource(mode.label)) },
                        leadingIcon = { Icon(imageVector = mode.icon, contentDescription = null) },
                        onClick = {
                            dismiss()
                            bloc.onLayoutModeSelected(mode)
                        },
                    )
                }
        }
    }
}

/**
 * Header control (tablet widths) that opens the reading options: the A−/A+ text size stepper and
 * the bold text toggle. On phones the same items sit inline in [CookModeOverflowMenu].
 */
@Composable
private fun CookModeTextOptionsButton(bloc: CookModeBloc, state: CookModeBloc.Model) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.Default.FormatSize,
                contentDescription = stringResource(Res.string.cook_mode_text_size),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            CookModeTextOptions(bloc = bloc, state = state)
        }
    }
}

/**
 * Menu rows for the reading options. Neither row dismisses the menu, so the reader can step the
 * size and watch the recipe text change behind it.
 */
@Composable
private fun ColumnScope.CookModeTextOptions(bloc: CookModeBloc, state: CookModeBloc.Model) {
    val dimens = ChefMateTheme.dimens
    Row(
        modifier = Modifier.padding(start = dimens.paddingSmall + dimens.paddingExtraSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = Icons.Default.FormatSize, contentDescription = null)
        Spacer(Modifier.width(dimens.paddingSmall + dimens.paddingExtraSmall))
        Text(
            text = stringResource(Res.string.cook_mode_text_size),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(dimens.paddingSmall))
        IconButton(onClick = bloc::onTextSizeDecreased, enabled = state.canDecreaseTextSize) {
            Icon(
                imageVector = Icons.Default.TextDecrease,
                contentDescription = stringResource(Res.string.cook_mode_text_smaller),
            )
        }
        IconButton(onClick = bloc::onTextSizeIncreased, enabled = state.canIncreaseTextSize) {
            Icon(
                imageVector = Icons.Default.TextIncrease,
                contentDescription = stringResource(Res.string.cook_mode_text_larger),
            )
        }
    }
    DropdownMenuItem(
        text = { Text(stringResource(Res.string.cook_mode_bold_text)) },
        leadingIcon = { Icon(imageVector = Icons.Default.FormatBold, contentDescription = null) },
        trailingIcon = {
            if (state.boldText) {
                Icon(imageVector = Icons.Default.Check, contentDescription = null)
            }
        },
        onClick = bloc::onBoldTextToggled,
    )
}

@Composable
private fun CookingPeekRow(
    title: String?,
    timers: List<CookTimer>,
    activeRecipeId: Long?,
    onIconClicked: () -> Unit,
    onTimerClicked: (String) -> Unit,
    onTimerDismissed: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onIconClicked) {
            Icon(
                imageVector = Icons.Default.Restaurant,
                contentDescription = stringResource(Res.string.cook_mode_whats_cooking),
            )
        }
        Spacer(Modifier.width(8.dp))
        if (timers.isEmpty()) {
            Text(
                text = title ?: stringResource(Res.string.cook_mode_no_active_recipe),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        } else {
            // Running timers take the title's place (it's already in the header) so they stay in
            // view whichever recipe or tab is showing.
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(ChefMateTheme.dimens.paddingSmall),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RunningTimerChips(
                    timers = timers,
                    activeRecipeId = activeRecipeId,
                    onClick = onTimerClicked,
                    onDismiss = onTimerDismissed,
                )
            }
        }
    }
}

@Composable
private fun CookModeBody(
    bloc: CookModeBloc,
    state: CookModeBloc.Model,
    windowSizeClass: WindowSizeClass,
    scale: Double,
    textStyle: CookTextStyle,
    bottomReserve: Dp,
    modifier: Modifier = Modifier,
    applyBottomInset: Boolean = true,
) {
    val recipe = state.activeRecipe
    when {
        state.isLoading -> LoadingState(modifier)
        recipe == null -> EmptyState(modifier)
        else -> {
            // Struck-out ingredients live in the BLoC, saved with the cooking session, so they
            // survive layout changes, switching recipes and reopening cook mode. The highlighted
            // direction is a lighter, screen-local marker that resets when the recipe changes.
            val ingredientLines = state.ingredientLines
            val crossedOut = state.crossedOutIngredients
            val onIngredientToggled: (Int) -> Unit = bloc::onIngredientToggled
            val directionParagraphs = state.directionSteps
            val stepTimers =
                remember(recipe.id, state.timers, bloc) {
                    StepTimers(recipe.id, state.timers, bloc::onStepTimerClicked)
                }
            var highlightedDirectionIndex by
                remember(recipe.id, recipe.directions) { mutableStateOf(-1) }
            val onDirectionToggled: (Int) -> Unit = { index ->
                highlightedDirectionIndex = if (highlightedDirectionIndex == index) -1 else index
            }

            CompositionLocalProvider(LocalCookTextStyle provides textStyle) {
                Box(modifier = modifier) {
                    when (state.layoutMode) {
                        CookModeBloc.LayoutMode.Stacked ->
                            StackedLayout(
                                ingredientLines = ingredientLines,
                                crossedOut = crossedOut,
                                onIngredientToggled = onIngredientToggled,
                                scale = scale,
                                directionParagraphs = directionParagraphs,
                                highlightedIndex = highlightedDirectionIndex,
                                onDirectionToggled = onDirectionToggled,
                                stepTimers = stepTimers,
                                bottomReserve = bottomReserve,
                                applyBottomInset = applyBottomInset,
                            )
                        CookModeBloc.LayoutMode.Split ->
                            when (windowSizeClass) {
                                WindowSizeClass.COMPACT ->
                                    SplitCompactLayout(
                                        ingredientLines = ingredientLines,
                                        crossedOut = crossedOut,
                                        onIngredientToggled = onIngredientToggled,
                                        scale = scale,
                                        directionParagraphs = directionParagraphs,
                                        highlightedIndex = highlightedDirectionIndex,
                                        onDirectionToggled = onDirectionToggled,
                                        stepTimers = stepTimers,
                                        bottomReserve = bottomReserve,
                                        applyBottomInset = applyBottomInset,
                                    )
                                WindowSizeClass.MEDIUM,
                                WindowSizeClass.EXPANDED ->
                                    SplitWideLayout(
                                        ingredientLines = ingredientLines,
                                        crossedOut = crossedOut,
                                        onIngredientToggled = onIngredientToggled,
                                        scale = scale,
                                        directionParagraphs = directionParagraphs,
                                        highlightedIndex = highlightedDirectionIndex,
                                        onDirectionToggled = onDirectionToggled,
                                        stepTimers = stepTimers,
                                        bottomReserve = bottomReserve,
                                        applyBottomInset = applyBottomInset,
                                    )
                            }
                        CookModeBloc.LayoutMode.Steps ->
                            StepsLayout(
                                bloc = bloc,
                                state = state,
                                scale = scale,
                                windowSizeClass = windowSizeClass,
                                stepTimers = stepTimers,
                                contentPadding =
                                    bodyContentPadding(bottomReserve, applyBottomInset),
                            )
                    }
                }
            }
        }
    }
}

/**
 * The reader's text preferences for the recipe lines. Provided at the body root rather than through
 * [LocalDensity]'s font scale so only ingredient and direction rows grow — section headers, tabs
 * and the toolbar keep their size.
 */
@Immutable private data class CookTextStyle(val scale: Float = 1f, val bold: Boolean = false)

private val LocalCookTextStyle = staticCompositionLocalOf { CookTextStyle() }

/**
 * A recipe line's style, scaled and weighted per [LocalCookTextStyle]. [base] defaults to the body
 * style of the list rows; the step-by-step view passes its larger styles.
 */
@Composable
internal fun cookLineTextStyle(
    base: TextStyle = MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp),
): TextStyle {
    val prefs = LocalCookTextStyle.current
    return base.copy(
        fontSize = base.fontSize.scaledBy(prefs.scale),
        lineHeight = base.lineHeight.scaledBy(prefs.scale),
        fontWeight = if (prefs.bold) FontWeight.Bold else base.fontWeight,
    )
}

private fun TextUnit.scaledBy(factor: Float): TextUnit = if (isSpecified) this * factor else this

@Composable
private fun LoadingState(modifier: Modifier) {
    val padding = ChefMateTheme.dimens.paddingNormal
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            PlusLoadingIndicator()
            Spacer(Modifier.height(padding))
            Text(stringResource(Res.string.cook_mode_loading))
        }
    }
}

@Composable
private fun EmptyState(modifier: Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(Res.string.cook_mode_no_active_recipe),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val AppBarHeight = 64.dp
private val BottomBarReserve = 96.dp

/**
 * Peek-state height of the persistent mobile sheet: enough room for the default drag handle (~48dp)
 * plus the IconButton + title row (~48dp). Anything larger leaves an awkward empty band between the
 * drag handle and the row content.
 */
private val MobilePeekHeight = 96.dp

/**
 * Cook Mode draws edge-to-edge with a floating top app bar (and on tablet a floating bottom bar),
 * so body padding must reserve room for those bars *plus* keep text out of any display cutout (e.g.
 * landscape camera hole on Pixel). On mobile the persistent bottom sheet handles its own spacing
 * via [BottomSheetScaffold]'s padding values, so the caller passes that peek as [bottomReserve] and
 * sets [applyBottomInset] = false (the sheet sits above and covers the bottom system inset).
 */
@Composable
internal fun bodyContentPadding(
    bottomReserve: Dp,
    applyBottomInset: Boolean = true,
): PaddingValues {
    val safe = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
    val layoutDir = LocalLayoutDirection.current
    val bottomInset = if (applyBottomInset) safe.calculateBottomPadding() else 0.dp
    return PaddingValues(
        start = safe.calculateStartPadding(layoutDir),
        end = safe.calculateEndPadding(layoutDir),
        top = safe.calculateTopPadding() + AppBarHeight,
        bottom = bottomInset + bottomReserve,
    )
}

@Composable
private fun StackedLayout(
    ingredientLines: List<String>,
    crossedOut: Set<Int>,
    onIngredientToggled: (Int) -> Unit,
    scale: Double,
    directionParagraphs: List<String>,
    highlightedIndex: Int,
    onDirectionToggled: (Int) -> Unit,
    stepTimers: StepTimers,
    bottomReserve: Dp,
    applyBottomInset: Boolean,
) {
    val padding = ChefMateTheme.dimens.paddingNormal
    val contentPadding = bodyContentPadding(bottomReserve, applyBottomInset)
    val layoutDir = LocalLayoutDirection.current
    val lazyListState = rememberLazyListState()

    val ingredientsTitle = stringResource(Res.string.cook_mode_ingredients)
    val directionsTitle = stringResource(Res.string.cook_mode_directions)

    // List layout (no sticky headers):
    //   indices 0..N-1     → ingredient items
    //   index  N           → directions section header (regular item, scrolls normally)
    //   indices N+1..      → direction items
    // Switch to "Directions" label when the directions header or a direction item is first visible.
    val currentSectionTitle by
        remember(ingredientLines.size) {
            derivedStateOf {
                if (lazyListState.firstVisibleItemIndex < ingredientLines.size) ingredientsTitle
                else directionsTitle
            }
        }

    // Measure the overlay header height so contentPadding reserves the same space below the
    // app bar. Starts at 0 on the first frame then stabilises immediately.
    var overlayHeaderHeightPx by remember { mutableStateOf(0) }
    val density = LocalDensity.current

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = lazyListState,
            contentPadding =
                PaddingValues(
                    start = contentPadding.calculateStartPadding(layoutDir) + padding,
                    end = contentPadding.calculateEndPadding(layoutDir) + padding,
                    top =
                        contentPadding.calculateTopPadding() +
                            with(density) { overlayHeaderHeightPx.toDp() },
                    bottom = contentPadding.calculateBottomPadding(),
                ),
            verticalArrangement = Arrangement.spacedBy(ChefMateTheme.dimens.paddingExtraSmall),
        ) {
            itemsIndexed(ingredientLines, key = { i, _ -> "ingredient_$i" }) { index, line ->
                IngredientRow(
                    text = line,
                    scale = scale,
                    crossedOut = index in crossedOut,
                    onClick = { onIngredientToggled(index) },
                )
            }
            // Directions header as a regular scrollable item — acts as a visual section divider.
            item(key = "directions_header") { CookSectionHeader(directionsTitle) }
            itemsIndexed(directionParagraphs, key = { i, _ -> "direction_$i" }) { index, paragraph
                ->
                DirectionRow(
                    text = paragraph,
                    highlighted = highlightedIndex == index,
                    onClick = { onDirectionToggled(index) },
                    stepIndex = index,
                    stepTimers = stepTimers,
                )
            }
        }

        // Overlay sticky header pinned to the bottom edge of the floating app bar.
        // Items scroll freely through/behind the transparent app bar; only this header is anchored.
        CookSectionHeader(
            title = currentSectionTitle,
            modifier =
                Modifier.fillMaxWidth()
                    .padding(top = contentPadding.calculateTopPadding())
                    .onSizeChanged { overlayHeaderHeightPx = it.height },
        )
    }
}

@Composable
private fun SplitCompactLayout(
    ingredientLines: List<String>,
    crossedOut: Set<Int>,
    onIngredientToggled: (Int) -> Unit,
    scale: Double,
    directionParagraphs: List<String>,
    highlightedIndex: Int,
    onDirectionToggled: (Int) -> Unit,
    stepTimers: StepTimers,
    bottomReserve: Dp,
    applyBottomInset: Boolean,
) {
    val padding = ChefMateTheme.dimens.paddingNormal
    val contentPadding = bodyContentPadding(bottomReserve, applyBottomInset)
    val layoutDir = LocalLayoutDirection.current
    val pagerState = rememberPagerState(pageCount = { 2 })
    val scope = rememberCoroutineScope()
    val tabs =
        listOf(
            stringResource(Res.string.cook_mode_ingredients),
            stringResource(Res.string.cook_mode_directions),
        )

    Column(
        modifier =
            Modifier.fillMaxSize()
                .padding(
                    start = contentPadding.calculateStartPadding(layoutDir),
                    end = contentPadding.calculateEndPadding(layoutDir),
                    top = contentPadding.calculateTopPadding(),
                    bottom = contentPadding.calculateBottomPadding(),
                ),
    ) {
        SecondaryTabRow(selectedTabIndex = pagerState.currentPage) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = pagerState.currentPage == index,
                    onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                    text = { Text(title) },
                )
            }
        }
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            beyondViewportPageCount = 1,
        ) { page ->
            Column(
                modifier =
                    Modifier.fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = padding),
                verticalArrangement = Arrangement.spacedBy(ChefMateTheme.dimens.paddingExtraSmall),
            ) {
                when (page) {
                    0 ->
                        ingredientLines.forEachIndexed { index, line ->
                            IngredientRow(
                                text = line,
                                scale = scale,
                                crossedOut = index in crossedOut,
                                onClick = { onIngredientToggled(index) },
                            )
                        }
                    1 ->
                        directionParagraphs.forEachIndexed { index, paragraph ->
                            DirectionRow(
                                text = paragraph,
                                highlighted = highlightedIndex == index,
                                onClick = { onDirectionToggled(index) },
                                stepIndex = index,
                                stepTimers = stepTimers,
                            )
                        }
                }
            }
        }
    }
}

@Composable
private fun SplitWideLayout(
    ingredientLines: List<String>,
    crossedOut: Set<Int>,
    onIngredientToggled: (Int) -> Unit,
    scale: Double,
    directionParagraphs: List<String>,
    highlightedIndex: Int,
    onDirectionToggled: (Int) -> Unit,
    stepTimers: StepTimers,
    bottomReserve: Dp,
    applyBottomInset: Boolean,
) {
    val padding = ChefMateTheme.dimens.paddingNormal
    val contentPadding = bodyContentPadding(bottomReserve, applyBottomInset)
    val layoutDir = LocalLayoutDirection.current
    var ingredientsWeight by remember { mutableStateOf(0.5f) }

    // Each column scrolls behind the floating bottom bar: reserve the bottom inset as the columns'
    // scroll padding rather than shrinking the Row, so long content runs all the way down to the
    // bar
    // instead of being clipped short above it (matching StackedLayout).
    val columnContentPadding =
        PaddingValues(
            start = padding,
            end = padding,
            bottom = contentPadding.calculateBottomPadding(),
        )

    Row(
        modifier =
            Modifier.fillMaxSize()
                .padding(
                    start = contentPadding.calculateStartPadding(layoutDir),
                    end = contentPadding.calculateEndPadding(layoutDir),
                    top = contentPadding.calculateTopPadding(),
                ),
    ) {
        LazyColumn(
            modifier = Modifier.weight(ingredientsWeight).fillMaxHeight(),
            contentPadding = columnContentPadding,
            verticalArrangement = Arrangement.spacedBy(ChefMateTheme.dimens.paddingExtraSmall),
        ) {
            stickyHeader(key = "ingredients_header") {
                CookSectionHeader(stringResource(Res.string.cook_mode_ingredients))
            }
            itemsIndexed(ingredientLines, key = { i, _ -> "ingredient_$i" }) { index, line ->
                IngredientRow(
                    text = line,
                    scale = scale,
                    crossedOut = index in crossedOut,
                    onClick = { onIngredientToggled(index) },
                )
            }
        }
        VerticalDragHandle(
            onDrag = { dx ->
                val deltaWeight = dx * 0.001f
                ingredientsWeight = (ingredientsWeight + deltaWeight).coerceIn(0.2f, 0.8f)
            },
        )
        LazyColumn(
            modifier = Modifier.weight(1f - ingredientsWeight).fillMaxHeight(),
            contentPadding = columnContentPadding,
            verticalArrangement = Arrangement.spacedBy(ChefMateTheme.dimens.paddingExtraSmall),
        ) {
            stickyHeader(key = "directions_header") {
                CookSectionHeader(stringResource(Res.string.cook_mode_directions))
            }
            itemsIndexed(directionParagraphs, key = { i, _ -> "direction_$i" }) { index, paragraph
                ->
                DirectionRow(
                    text = paragraph,
                    highlighted = highlightedIndex == index,
                    onClick = { onDirectionToggled(index) },
                    stepIndex = index,
                    stepTimers = stepTimers,
                )
            }
        }
    }
}

@Composable
private fun VerticalDragHandle(onDrag: (Float) -> Unit) {
    Box(
        modifier =
            Modifier.width(16.dp).fillMaxHeight().pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDrag(dragAmount.x)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier.width(4.dp)
                    .height(40.dp)
                    .background(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = MaterialTheme.shapes.small,
                    ),
        )
    }
}

@Composable
private fun CookSectionHeader(title: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp),
        )
        HorizontalDivider()
    }
}

@Composable
internal fun IngredientRow(
    text: String,
    scale: Double,
    crossedOut: Boolean,
    onClick: () -> Unit,
    /** Overrides the recipe-line style; by default it follows the reader's text preferences. */
    textStyle: TextStyle? = null,
) {
    if (IngredientSection.isHeader(text)) {
        // Sub-section header (e.g. "For the sauce:") — bold and not crossable.
        Text(
            text = text,
            style =
                MaterialTheme.typography.titleSmall.let {
                    val factor = LocalCookTextStyle.current.scale
                    it.copy(
                        fontSize = it.fontSize.scaledBy(factor),
                        lineHeight = it.lineHeight.scaledBy(factor),
                    )
                },
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier =
                Modifier.fillMaxWidth()
                    .padding(
                        top = ChefMateTheme.dimens.paddingSmall,
                        bottom = ChefMateTheme.dimens.paddingExtraSmall,
                    ),
        )
        return
    }
    // Scale the marker-stripped content so a leading bullet doesn't hide the amount.
    val rendered =
        remember(text, scale) {
            val parsed = parseListLine(text)
            parsed
                .copy(content = IngredientScaler.scale(parsed.content, scale))
                .toDisplayAnnotatedString()
        }
    Text(
        text = rendered,
        style = textStyle ?: cookLineTextStyle(),
        textDecoration = if (crossedOut) TextDecoration.LineThrough else TextDecoration.None,
        color =
            if (crossedOut) {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        modifier =
            Modifier.fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = ChefMateTheme.dimens.paddingExtraSmall),
    )
}

@Composable
private fun DirectionRow(
    text: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    stepIndex: Int,
    stepTimers: StepTimers,
) {
    val dimens = ChefMateTheme.dimens
    val rendered = remember(text) { parseListLine(text).toDisplayAnnotatedString() }
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .clickable(onClick = onClick)
                .then(
                    if (highlighted) {
                        Modifier.background(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(dimens.paddingSmall),
                        )
                    } else {
                        Modifier
                    },
                )
                .padding(
                    vertical = dimens.paddingExtraSmall,
                    horizontal = dimens.paddingExtraSmall,
                ),
    ) {
        Text(text = rendered, style = cookLineTextStyle())
        // Durations in the step ("bake 25 minutes") become tap-to-start timers.
        StepTimerChips(text = text, stepIndex = stepIndex, stepTimers = stepTimers)
    }
}

@Composable
private fun CookModeBottomBar(
    chips: List<CookModeBloc.Model.Chip>,
    timers: List<CookTimer>,
    activeRecipeId: Long?,
    onWhatsCookingClicked: () -> Unit,
    onChipClicked: (Long) -> Unit,
    onTimerClicked: (String) -> Unit,
    onTimerDismissed: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BottomAppBar(
        modifier = modifier.fillMaxWidth(),
        // Stable insets so closing Cook Mode (a movableContent move) doesn't crash iOS; see
        // stableWindowInsets().
        windowInsets =
            WindowInsets.systemBars
                .union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                .stableWindowInsets(),
    ) {
        IconButton(onClick = onWhatsCookingClicked) {
            Icon(
                imageVector = Icons.Default.Restaurant,
                contentDescription = stringResource(Res.string.cook_mode_whats_cooking),
            )
        }
        LazyRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            contentPadding = PaddingValues(horizontal = 4.dp),
        ) {
            // Running timers lead the bar so they stay visible across recipe chips.
            if (timers.isNotEmpty()) {
                item(key = "timers") {
                    Row(
                        horizontalArrangement =
                            Arrangement.spacedBy(ChefMateTheme.dimens.paddingSmall),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RunningTimerChips(
                            timers = timers,
                            activeRecipeId = activeRecipeId,
                            onClick = onTimerClicked,
                            onDismiss = onTimerDismissed,
                        )
                        VerticalDivider(modifier = Modifier.height(24.dp))
                    }
                }
            }
            items(chips, key = { it.recipeId }) { chip ->
                FilterChip(
                    selected = chip.isActive,
                    onClick = { onChipClicked(chip.recipeId) },
                    label = { Text(chip.title, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(),
                )
            }
        }
    }
}
