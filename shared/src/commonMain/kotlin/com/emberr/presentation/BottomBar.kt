// The phone's floating bottom bar: the main screens, search, voice tasks and the open notes.
package com.emberr.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FloatSpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.system.triggerTickHapticFeedback
import com.emberr.presentation.navigation.Screen
import com.emberr.presentation.notetabs.NoteTabsCountIcon
import com.emberr.presentation.shared.canvas.CanvasToolPill
import com.emberr.presentation.shared.canvas.CanvasToolPillLook
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.visuals.EmberrShadowElevation
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.input.IconTooltipPosition
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBlur
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.ui.theme.stillPaperGrain
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.daily
import emberr.shared.generated.resources.house
import emberr.shared.generated.resources.microphone
import emberr.shared.generated.resources.search
import emberr.shared.generated.resources.x
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.note_tabs_title
import emberr.shared.generated.resources.app_shell_clear_search
import emberr.shared.generated.resources.app_shell_close_search
import emberr.shared.generated.resources.app_shell_daily_notes
import emberr.shared.generated.resources.app_shell_home
import emberr.shared.generated.resources.app_shell_mic
import emberr.shared.generated.resources.app_shell_search
import emberr.shared.generated.resources.app_shell_search_anything
import emberr.shared.generated.resources.app_shell_voice_task
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.roundToInt

internal val EXPANDED_BOTTOM_BAR_PILL_HEIGHT = 52.dp
internal val COMPACT_BOTTOM_BAR_PILL_HEIGHT = 44.dp
internal val BOTTOM_BAR_BOTTOM_PADDING = 12.dp
internal val COMPACT_BOTTOM_BAR_BOTTOM_PADDING = 10.dp
internal val BOTTOM_BAR_PILL_SHRINK_COMPENSATION = (EXPANDED_BOTTOM_BAR_PILL_HEIGHT - COMPACT_BOTTOM_BAR_PILL_HEIGHT) / 2
private const val ALWAYS_SHOWN_BOTTOM_BAR_ITEM_COUNT = 3
private const val MAX_BOTTOM_BAR_ITEM_COUNT = 5
private val BOTTOM_BAR_ITEM_SPACING = 6.dp
private val BOTTOM_BAR_ITEMS_PADDING = 6.dp
private val BOTTOM_BAR_SIDE_INSET = 12.dp
private val COMPACT_BOTTOM_BAR_SIDE_INSET = 24.dp
private const val TAB_ICON_COLOR_FADE_MILLIS = 250
internal const val BOTTOM_BAR_MORPH_MILLIS = 350
private const val MAIN_ITEMS_FADE_SPEED = 2.5f
private const val CANVAS_TOOLS_FADE_START = 0.4f
private const val DAILY_TAB_INDEX = 0
private const val HOME_TAB_INDEX_WITH_DAILY = 1
private const val PRESSED_TAB_HIGHLIGHT_SCALE = 1.12f
private const val TAB_HIGHLIGHT_WIDEN_PER_TAB_PER_SECOND = 0.03f
private const val MAX_TAB_HIGHLIGHT_WIDEN = 0.22f
private const val TAB_HIGHLIGHT_SWELL_PER_TAB_PER_SECOND = 0.01f
private const val MAX_TAB_HIGHLIGHT_SWELL = 0.05f
private const val RELEASE_VELOCITY_PROJECTION_SECONDS = 0.1f
private val TAB_HIGHLIGHT_PRESS_SPRING = spring<Float>(dampingRatio = 0.6f, stiffness = 600f)
private val TAB_HIGHLIGHT_RELEASE_SPRING = spring<Float>(dampingRatio = 0.55f, stiffness = 350f)
private val TAB_HIGHLIGHT_FOLLOW_FINGER_SPRING = FloatSpringSpec(dampingRatio = 0.85f, stiffness = 500f)
private val TAB_HIGHLIGHT_SETTLE_SPRING = spring<Float>(dampingRatio = 0.7f, stiffness = 380f)

/** Shows the bottom bar, which turns into the search field while searching and into a round tabs button inside a note, splitting off the tool pill on a canvas. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun EmberrBottomBar(
    modifier: Modifier = Modifier,
    navController: NavHostController,
    hazeState: HazeState,
    sharedTransitionScope: SharedTransitionScope,
    bottomBarAnimatedVisibilityScope: AnimatedVisibilityScope,
    currentRoute: String?,
    activeTab: String,
    noteTabCount: Int,
    onLeaveOpenNotes: () -> Unit,
    onOpenNoteTabsFromNote: () -> Unit,
    canvasToolPill: CanvasToolPill?,
    onSearchClick: () -> Unit,
    onMicClick: () -> Unit,
    isDailyNotesEnabled: Boolean = true,
    isMicButtonVisible: Boolean = true,
    isListening: Boolean = false,
    isCompact: Boolean = false,
    isSearchMode: Boolean = false,
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    onCloseSearch: () -> Unit = {}
) {
    val isNoteOpen = currentRoute == Screen.Note.route
    val isSmall = isNoteOpen || (isCompact && !isSearchMode)
    val noteButtonProgress by animateFloatAsState(
        targetValue = if (isNoteOpen) 1f else 0f,
        animationSpec = tween(durationMillis = BOTTOM_BAR_MORPH_MILLIS, easing = FastOutSlowInEasing)
    )
    val mainItemsAlpha = (1f - noteButtonProgress * MAIN_ITEMS_FADE_SPEED).coerceAtLeast(0f)
    val canvasToolsAlpha = ((noteButtonProgress - CANVAS_TOOLS_FADE_START) / (1f - CANVAS_TOOLS_FADE_START)).coerceAtLeast(0f)

    val barAnimationSpec = tween<Dp>(durationMillis = BOTTOM_BAR_MORPH_MILLIS, easing = FastOutSlowInEasing)
    val barSize by animateDpAsState(
        targetValue = if (isSmall) {
            COMPACT_BOTTOM_BAR_PILL_HEIGHT
        } else {
            EXPANDED_BOTTOM_BAR_PILL_HEIGHT
        },
        animationSpec = barAnimationSpec
    )
    val bottomGap by animateDpAsState(
        targetValue = if (isSmall) COMPACT_BOTTOM_BAR_BOTTOM_PADDING else BOTTOM_BAR_BOTTOM_PADDING,
        animationSpec = barAnimationSpec
    )
    val topGap = EXPANDED_BOTTOM_BAR_PILL_HEIGHT + BOTTOM_BAR_BOTTOM_PADDING - barSize - bottomGap
    val horizontalInset by animateDpAsState(
        targetValue = when {
            isSearchMode || isNoteOpen -> 0.dp
            isCompact -> COMPACT_BOTTOM_BAR_SIDE_INSET
            else -> BOTTOM_BAR_SIDE_INSET
        },
        animationSpec = barAnimationSpec
    )
    val navItemHeight = barSize - BOTTOM_BAR_ITEMS_PADDING * 2

    val optionalItemsShown = listOf(isDailyNotesEnabled, !isDesktopPlatform && isMicButtonVisible).count { isShown -> isShown }
    val shownItemCount = ALWAYS_SHOWN_BOTTOM_BAR_ITEM_COUNT + optionalItemsShown
    val barWidthFraction by animateFloatAsState(
        targetValue = if (isSearchMode) 1f else shownItemCount.toFloat() / MAX_BOTTOM_BAR_ITEM_COUNT,
        animationSpec = tween(durationMillis = BOTTOM_BAR_MORPH_MILLIS, easing = FastOutSlowInEasing)
    )

    val isNoteTabsScreenOpen = currentRoute == Screen.NoteTabs.route
    val selectedTab = if (currentRoute == Screen.Daily.route || currentRoute == Screen.Home.route) currentRoute else activeTab
    val homeTabIndex = if (isDailyNotesEnabled) HOME_TAB_INDEX_WITH_DAILY else 0
    val noteTabsIndex = shownItemCount - 1
    val selectedTabIndex = when {
        isNoteTabsScreenOpen -> noteTabsIndex
        selectedTab == Screen.Home.route -> homeTabIndex
        else -> DAILY_TAB_INDEX
    }
    val tabHighlight = rememberTabHighlightMotion(selectedTabIndex)
    val highlightedTabIndex by remember { derivedStateOf { tabHighlight.position.value.roundToInt() } }

    /** Closes the note behind the open notes screen, so switching to Daily or Home can't bring it back. */
    fun leaveNoteBehindOpenNotes() {
        val isNoteBehind = navController.previousBackStackEntry?.destination?.route == Screen.Note.route
        if (navController.currentDestination?.route == Screen.NoteTabs.route && isNoteBehind) onLeaveOpenNotes()
    }

    /** Switches to the daily page. */
    fun openDaily() {
        leaveNoteBehindOpenNotes()
        if (navController.currentDestination?.route != Screen.Daily.route) navController.navigate(Screen.Daily.createRoute()) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    /** Switches to Home. */
    fun openHome() {
        leaveNoteBehindOpenNotes()
        if (navController.currentDestination?.route != Screen.Home.route) navController.navigate(Screen.Home.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    /** Opens the open notes screen, always from the top of its list. */
    fun openNoteTabs() {
        val openRoute = navController.currentDestination?.route
        if (openRoute == Screen.NoteTabs.route) return
        if (openRoute == Screen.Note.route) {
            onOpenNoteTabsFromNote()
            return
        }
        navController.navigate(Screen.NoteTabs.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
        }
    }

    /** Returns the place of the open tab, counting Daily and Home only. */
    fun currentTabIndex(): Int =
        if (navController.currentDestination?.route == Screen.Home.route) HOME_TAB_INDEX_WITH_DAILY else DAILY_TAB_INDEX

    /** Opens the tab the dragged highlight was dropped on, with a light vibration. */
    fun openTabWhereHighlightLanded(landingTabIndex: Int) {
        if (landingTabIndex == currentTabIndex()) return
        triggerTickHapticFeedback()
        if (landingTabIndex == HOME_TAB_INDEX_WITH_DAILY) openHome() else openDaily()
    }

    val density = LocalDensity.current
    val keyboardInsets = WindowInsets.ime
    val navigationBarInsets = WindowInsets.navigationBars
    var isFollowingKeyboard by remember { mutableStateOf(false) }
    // Lifts the bar with the keyboard while searching, until the keyboard has fully closed
    LaunchedEffect(isSearchMode) {
        if (isSearchMode) {
            isFollowingKeyboard = true
        } else {
            snapshotFlow { keyboardInsets.getBottom(density) }.first { it == 0 }
            isFollowingKeyboard = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            // Moves the bar without changing its height, which the screens behind it use as bottom padding
            .offset {
                val keyboardLift = keyboardInsets.getBottom(this) - navigationBarInsets.getBottom(this)
                IntOffset(0, if (isFollowingKeyboard) -keyboardLift.coerceAtLeast(0) else 0)
            }
            .navigationBarsPadding()
            .padding(
                top = topGap,
                bottom = bottomGap,
                start = 16.dp,
                end = 16.dp
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        val isMorphing = bottomBarAnimatedVisibilityScope.transition.isRunning
        val shadowElevation by animateDpAsState(
            targetValue = if (isMorphing) EmberrShadowElevation.None else EmberrShadowElevation.Standard,
            animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing)
        )
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            canvasToolPill?.invoke(
                CanvasToolPillLook(
                    hazeState = hazeState,
                    pillModifier = Modifier
                        .moveFromFullBarToLeft(horizontalInset, barWidthFraction, noteButtonProgress)
                        .height(barSize),
                    toolsModifier = Modifier
                        .narrowFromFullBar(horizontalInset, barWidthFraction, noteButtonProgress)
                        .alpha(canvasToolsAlpha)
                )
            )
            Surface(
                shape = CircleShape,
                color = Color.Transparent,
                modifier = Modifier
                    .padding(horizontal = horizontalInset)
                    .shrinkIntoNoteButton(barWidthFraction, noteButtonProgress)
                    .height(barSize)
                    .then(
                        with(sharedTransitionScope) {
                            Modifier.sharedBounds(
                                sharedContentState = rememberSharedContentState(key = "bottomBarPill"),
                                animatedVisibilityScope = bottomBarAnimatedVisibilityScope,
                                boundsTransform = { _, _ -> tween(durationMillis = 300, easing = FastOutSlowInEasing) }
                            )
                        }
                    )
                    .stillPaperGrain(CircleShape, holdsStill = true)
                    .emberrBorder(CircleShape)
                    .customEmberrShadow(CircleShape, elevation = shadowElevation)
                    .clip(CircleShape)
                    .emberrBlur(hazeState, EmberrBlur.Regular)
            ) {
                AnimatedContent(
                    targetState = isSearchMode,
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                    modifier = with(sharedTransitionScope) {
                        Modifier
                            .fillMaxSize()
                            .padding(BOTTOM_BAR_ITEMS_PADDING)
                            .skipToLookaheadSize()
                    },
                    label = "bottom_bar_search_morph"
                ) { showSearchField ->
                    if (showSearchField) {
                        BottomBarSearchField(
                            query = searchQuery,
                            onQueryChange = onSearchQueryChange,
                            onCloseClick = {
                                if (searchQuery.isEmpty()) onCloseSearch() else onSearchQueryChange("")
                            }
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (isDailyNotesEnabled && !isNoteTabsScreenOpen && !isNoteOpen) {
                                        Modifier.dragsTabHighlight(
                                            motion = tabHighlight,
                                            tabCount = shownItemCount,
                                            currentTabIndex = { currentTabIndex() },
                                            onLand = { landingTabIndex -> openTabWhereHighlightLanded(landingTabIndex) }
                                        )
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Box(
                                modifier = Modifier
                                    .placeOverTab(
                                        tabIndex = { tabHighlight.position.value },
                                        tabCount = shownItemCount,
                                        tabSpacing = BOTTOM_BAR_ITEM_SPACING
                                    )
                                    .height(navItemHeight)
                                    .graphicsLayer {
                                        val speed = abs(tabHighlight.tabsPerSecond)
                                        val pressScale = tabHighlight.pressScale.value
                                        scaleX = pressScale * (1f + (speed * TAB_HIGHLIGHT_WIDEN_PER_TAB_PER_SECOND).coerceAtMost(MAX_TAB_HIGHLIGHT_WIDEN))
                                        scaleY = pressScale * (1f + (speed * TAB_HIGHLIGHT_SWELL_PER_TAB_PER_SECOND).coerceAtMost(MAX_TAB_HIGHLIGHT_SWELL))
                                    }
                                    .alpha(mainItemsAlpha)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surface)
                            )
                            BottomBarItems(
                                itemHeight = navItemHeight,
                                mainItemsAlpha = mainItemsAlpha,
                                noteButtonProgress = noteButtonProgress,
                                highlightedTabIndex = highlightedTabIndex,
                                homeTabIndex = homeTabIndex,
                                noteTabsIndex = noteTabsIndex,
                                noteTabCount = noteTabCount,
                                isNoteOpen = isNoteOpen,
                                isDailyNotesEnabled = isDailyNotesEnabled,
                                isMicButtonVisible = isMicButtonVisible,
                                isListening = isListening,
                                onOpenDaily = { openDaily() },
                                onOpenHome = { openHome() },
                                onSearchClick = onSearchClick,
                                onMicClick = onMicClick,
                                onOpenNoteTabs = { openNoteTabs() }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Shows the buttons in the bar; inside a note only the open notes button stays, and the others shrink away. */
@Composable
private fun BottomBarItems(
    itemHeight: Dp,
    mainItemsAlpha: Float,
    noteButtonProgress: Float,
    highlightedTabIndex: Int,
    homeTabIndex: Int,
    noteTabsIndex: Int,
    noteTabCount: Int,
    isNoteOpen: Boolean,
    isDailyNotesEnabled: Boolean,
    isMicButtonVisible: Boolean,
    isListening: Boolean,
    onOpenDaily: () -> Unit,
    onOpenHome: () -> Unit,
    onSearchClick: () -> Unit,
    onMicClick: () -> Unit,
    onOpenNoteTabs: () -> Unit
) {
    val defaultContentColor = MaterialTheme.colorScheme.onSurface

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(BOTTOM_BAR_ITEM_SPACING * (1f - noteButtonProgress), Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (noteButtonProgress < 1f) {
            val mainItemModifier = Modifier
                .weight(1f - noteButtonProgress)
                .height(itemHeight)
                .alpha(mainItemsAlpha)
            if (isDailyNotesEnabled) {
                BottomNavItem(
                    icon = painterResource(Res.drawable.daily),
                    tooltip = stringResource(Res.string.app_shell_daily_notes),
                    isSelected = highlightedTabIndex == DAILY_TAB_INDEX,
                    modifier = mainItemModifier,
                    onClick = onOpenDaily
                )
            }
            BottomNavItem(
                icon = painterResource(Res.drawable.house),
                tooltip = stringResource(Res.string.app_shell_home),
                isSelected = highlightedTabIndex == homeTabIndex,
                modifier = mainItemModifier,
                onClick = onOpenHome
            )
            BottomNavItem(
                icon = painterResource(Res.drawable.search),
                tooltip = stringResource(Res.string.app_shell_search),
                isSelected = false,
                modifier = mainItemModifier,
                onClick = onSearchClick
            )
            if (!isDesktopPlatform && isMicButtonVisible) {
                Surface(
                    shape = CircleShape,
                    color = if (isListening) defaultContentColor else Color.Transparent,
                    contentColor = if (isListening) MaterialTheme.colorScheme.background else defaultContentColor.copy(alpha = 0.6f),
                    modifier = mainItemModifier
                        .clip(CircleShape)
                        .clickable { onMicClick() }
                ) {
                    IconTooltip(text = stringResource(Res.string.app_shell_voice_task), position = IconTooltipPosition.Above) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(painterResource(Res.drawable.microphone), stringResource(Res.string.app_shell_mic), modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
        BottomNavItem(
            tooltip = stringResource(Res.string.note_tabs_title),
            isSelected = isNoteOpen || highlightedTabIndex == noteTabsIndex,
            modifier = Modifier.weight(1f).height(itemHeight),
            onClick = onOpenNoteTabs
        ) { tint ->
            NoteTabsCountIcon(count = noteTabCount, tint = tint)
        }
    }
}

/** Shows the search field that takes the place of the bar's buttons, and opens the keyboard. */
@Composable
internal fun BottomBarSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onCloseClick: () -> Unit,
    placeholder: String = stringResource(Res.string.app_shell_search_anything),
    isSearchIconVisible: Boolean = true
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    // Puts the cursor in the field and opens the keyboard when search opens
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
        keyboardController?.show()
    }

    Row(
        modifier = Modifier.fillMaxSize().padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(Res.drawable.search),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
            modifier = Modifier.size(18.dp).alpha(if (isSearchIconVisible) 1f else 0f)
        )
        Spacer(modifier = Modifier.width(10.dp))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.primary),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
            modifier = Modifier.weight(1f).focusRequester(focusRequester),
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    innerTextField()
                }
            }
        )
        IconTooltip(text = if (query.isEmpty()) stringResource(Res.string.app_shell_close_search) else stringResource(Res.string.app_shell_clear_search), position = IconTooltipPosition.Above) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(remember { MutableInteractionSource() }, null, onClick = onCloseClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(Res.drawable.x),
                    contentDescription = if (query.isEmpty()) stringResource(Res.string.app_shell_close_search) else stringResource(Res.string.app_shell_clear_search),
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

/** Shows one bottom bar button with an icon. */
@Composable
private fun BottomNavItem(
    icon: Painter,
    tooltip: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    BottomNavItem(tooltip = tooltip, isSelected = isSelected, modifier = modifier, onClick = onClick) { tint ->
        Icon(icon, contentDescription = tooltip, tint = tint, modifier = Modifier.size(20.dp))
    }
}

/** Shows one bottom bar button; its content is drawn in the given color, stronger while selected. */
@Composable
private fun BottomNavItem(
    tooltip: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable (tint: Color) -> Unit
) {
    val iconColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(0.6f),
        animationSpec = tween(durationMillis = TAB_ICON_COLOR_FADE_MILLIS, easing = FastOutSlowInEasing)
    )

    val showsTooltip = isDesktopPlatform || !isSelected

    Surface(
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = iconColor,
        border = BorderStroke(1.dp, Color.Transparent),
        modifier = modifier
            .clip(CircleShape)
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClick)
    ) {
        IconTooltip(text = tooltip.takeIf { showsTooltip }, position = IconTooltipPosition.Above) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                content(iconColor)
            }
        }
    }
}

/** Returns how wide the full bar is in the given space. */
private fun Density.fullBarWidth(availableWidth: Int, horizontalInset: Dp, barWidthFraction: Float): Int =
    ((availableWidth - horizontalInset.roundToPx() * 2) * barWidthFraction).roundToInt()

/** Places the canvas tool pill: at the full bar's left edge at first, at the screen's left side inside a canvas. */
private fun Modifier.moveFromFullBarToLeft(horizontalInset: Dp, barWidthFraction: Float, noteButtonProgress: Float): Modifier =
    this.layout { measurable, constraints ->
        val availableWidth = constraints.maxWidth
        val placeable = measurable.measure(constraints.copy(minWidth = 0))
        val fullBarLeft = (availableWidth - fullBarWidth(availableWidth, horizontalInset, barWidthFraction)) / 2
        layout(availableWidth, placeable.height) {
            placeable.place(lerp(fullBarLeft, 0, noteButtonProgress), 0)
        }
    }

/** Sets the canvas tool pill's width: as wide as the full bar at first, just wide enough for its tools inside a canvas. */
private fun Modifier.narrowFromFullBar(horizontalInset: Dp, barWidthFraction: Float, noteButtonProgress: Float): Modifier =
    this.layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minWidth = 0))
        val widthAsFullBar = fullBarWidth(constraints.maxWidth, horizontalInset, barWidthFraction)
        layout(lerp(widthAsFullBar, placeable.width, noteButtonProgress), placeable.height) {
            placeable.place(0, 0)
        }
    }

/** Sets the bar's width and place: centered while it is the full bar, a circle at the right edge inside a note. */
private fun Modifier.shrinkIntoNoteButton(barWidthFraction: Float, noteButtonProgress: Float): Modifier =
    this.layout { measurable, constraints ->
        val availableWidth = constraints.maxWidth
        val fullBarWidth = (availableWidth * barWidthFraction).roundToInt()
        val width = lerp(fullBarWidth, COMPACT_BOTTOM_BAR_PILL_HEIGHT.roundToPx(), noteButtonProgress)
        val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
        val centeredLeft = (availableWidth - width) / 2
        layout(availableWidth, placeable.height) {
            placeable.place(lerp(centeredLeft, availableWidth - width, noteButtonProgress), 0)
        }
    }

/** Makes the highlight as wide as one tab and places it over the given position, which can be between two tabs. */
private fun Modifier.placeOverTab(tabIndex: () -> Float, tabCount: Int, tabSpacing: Dp): Modifier = this.layout { measurable, constraints ->
    val spacingPx = tabSpacing.roundToPx()
    val tabWidth = ((constraints.maxWidth - spacingPx * (tabCount - 1)) / tabCount).coerceAtLeast(0)
    val placeable = measurable.measure(constraints.copy(minWidth = tabWidth, maxWidth = tabWidth))
    layout(constraints.maxWidth, placeable.height) {
        placeable.place(((tabWidth + spacingPx) * tabIndex()).roundToInt(), 0)
    }
}

/** Moves the highlight behind the selected tab: sliding, following a finger and growing while pressed. */
private class TabHighlightMotion(initialTabIndex: Int, private val coroutineScope: CoroutineScope) {
    val position = Animatable(initialTabIndex.toFloat())
    val pressScale = Animatable(1f)
    var tabsPerSecond by mutableFloatStateOf(0f)
        private set

    /** Slides the highlight to a tab, continuing at its current speed. */
    suspend fun slideTo(tabIndex: Int) {
        position.animateTo(tabIndex.toFloat(), TAB_HIGHLIGHT_SETTLE_SPRING, initialVelocity = tabsPerSecond) {
            tabsPerSecond = velocity
        }
        tabsPerSecond = 0f
    }

    /** Starts sliding to a tab without waiting for it to arrive. */
    fun startSlidingTo(tabIndex: Int) {
        // Slides in the background, so the finger gesture can end right away
        coroutineScope.launch { slideTo(tabIndex) }
    }

    /** Moves the highlight after the finger, frame by frame, until the returned job is cancelled. */
    fun startFollowingFinger(fingerPosition: () -> Float): Job =
        // Moves the highlight a little closer to the finger on every frame
        coroutineScope.launch {
            var previousFrameNanos = withFrameNanos { frameNanos -> frameNanos }
            while (true) {
                val frameNanos = withFrameNanos { frameNanos -> frameNanos }
                val elapsedNanos = frameNanos - previousFrameNanos
                previousFrameNanos = frameNanos
                val currentPosition = position.value
                val targetPosition = fingerPosition()
                val startVelocity = tabsPerSecond
                tabsPerSecond = TAB_HIGHLIGHT_FOLLOW_FINGER_SPRING.getVelocityFromNanos(elapsedNanos, currentPosition, targetPosition, startVelocity)
                position.snapTo(
                    TAB_HIGHLIGHT_FOLLOW_FINGER_SPRING.getValueFromNanos(elapsedNanos, currentPosition, targetPosition, startVelocity)
                )
            }
        }

    /** Grows the highlight while it is pressed. */
    fun lift() {
        // Grows with a small bounce
        coroutineScope.launch { pressScale.animateTo(PRESSED_TAB_HIGHLIGHT_SCALE, TAB_HIGHLIGHT_PRESS_SPRING) }
    }

    /** Brings the highlight back to its normal size. */
    fun lower() {
        // Shrinks back with a small bounce
        coroutineScope.launch { pressScale.animateTo(1f, TAB_HIGHLIGHT_RELEASE_SPRING) }
    }
}

/** Keeps the highlight's motion, and slides it whenever another tab is selected. */
@Composable
private fun rememberTabHighlightMotion(selectedTabIndex: Int): TabHighlightMotion {
    val coroutineScope = rememberCoroutineScope()
    val motion = remember { TabHighlightMotion(selectedTabIndex, coroutineScope) }
    // Slides the highlight to the selected tab
    LaunchedEffect(selectedTabIndex) {
        motion.slideTo(selectedTabIndex)
    }
    return motion
}

/** Lets a finger drag the highlight between Daily and Home, and reports the tab it is dropped on. */
private fun Modifier.dragsTabHighlight(
    motion: TabHighlightMotion,
    tabCount: Int,
    currentTabIndex: () -> Int,
    onLand: (landingTabIndex: Int) -> Unit
): Modifier = this.pointerInput(motion, tabCount) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val spacingPx = BOTTOM_BAR_ITEM_SPACING.toPx()
        val tabWidthPx = (size.width - spacingPx * (tabCount - 1)) / tabCount
        val tabStepPx = tabWidthPx + spacingPx
        val highlightStartPx = motion.position.value * tabStepPx
        if (down.position.x !in highlightStartPx..(highlightStartPx + tabWidthPx)) return@awaitEachGesture

        motion.lift()
        var fingerPosition = motion.position.value
        val followFingerJob = motion.startFollowingFinger { fingerPosition }
        var hasLanded = false
        try {
            /** Moves the finger position by a distance on screen, without leaving the two tabs. */
            fun moveFingerBy(distancePx: Float) {
                fingerPosition = (fingerPosition + distancePx / tabStepPx)
                    .coerceIn(DAILY_TAB_INDEX.toFloat(), HOME_TAB_INDEX_WITH_DAILY.toFloat())
            }
            val velocityTracker = VelocityTracker()
            velocityTracker.addPointerInputChange(down)
            val dragStart = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
                change.consume()
                velocityTracker.addPointerInputChange(change)
                moveFingerBy(overSlop)
            }
            if (dragStart != null) {
                horizontalDrag(dragStart.id) { change ->
                    moveFingerBy(change.positionChange().x)
                    velocityTracker.addPointerInputChange(change)
                    change.consume()
                }
                followFingerJob.cancel()
                val releaseTabsPerSecond = velocityTracker.calculateVelocity().x / tabStepPx
                val projectedPosition = fingerPosition + releaseTabsPerSecond * RELEASE_VELOCITY_PROJECTION_SECONDS
                val landingTabIndex = projectedPosition.roundToInt().coerceIn(DAILY_TAB_INDEX, HOME_TAB_INDEX_WITH_DAILY)
                motion.startSlidingTo(landingTabIndex)
                hasLanded = true
                onLand(landingTabIndex)
            }
        } finally {
            followFingerJob.cancel()
            if (!hasLanded) motion.startSlidingTo(currentTabIndex())
            motion.lower()
        }
    }
}
