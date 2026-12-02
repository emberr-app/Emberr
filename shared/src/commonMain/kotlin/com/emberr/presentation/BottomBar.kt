package com.emberr.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.navigation.Screen
import com.emberr.presentation.shared.components.BottomBarInputRequest
import com.emberr.presentation.shared.components.BottomBarInputState
import com.emberr.presentation.shared.components.EmberrBlur
import com.emberr.presentation.shared.components.EmberrShadowElevation
import com.emberr.presentation.shared.components.IconTooltip
import com.emberr.presentation.shared.components.IconTooltipPosition
import com.emberr.presentation.shared.components.NoRippleIndicationNodeFactory
import com.emberr.presentation.shared.components.customEmberrShadow
import com.emberr.presentation.shared.components.emberrBlur
import com.emberr.presentation.shared.components.emberrBorder
import com.emberr.ui.theme.stillPaperGrain
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.flow.first
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.astroid
import emberr.shared.generated.resources.check
import emberr.shared.generated.resources.daily
import emberr.shared.generated.resources.house
import emberr.shared.generated.resources.microphone
import emberr.shared.generated.resources.search
import emberr.shared.generated.resources.x
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.app_shell_ask_ai
import emberr.shared.generated.resources.app_shell_clear_search
import emberr.shared.generated.resources.app_shell_close_search
import emberr.shared.generated.resources.app_shell_daily_notes
import emberr.shared.generated.resources.app_shell_home
import emberr.shared.generated.resources.app_shell_mic
import emberr.shared.generated.resources.app_shell_search
import emberr.shared.generated.resources.app_shell_search_anything
import emberr.shared.generated.resources.app_shell_voice_task
import emberr.shared.generated.resources.common_cancel
import org.jetbrains.compose.resources.stringResource

internal val EXPANDED_BOTTOM_BAR_PILL_HEIGHT = 52.dp
internal val COMPACT_BOTTOM_BAR_PILL_HEIGHT = 44.dp
internal val BOTTOM_BAR_BOTTOM_PADDING = 12.dp
internal val COMPACT_BOTTOM_BAR_BOTTOM_PADDING = 10.dp
internal val BOTTOM_BAR_PILL_SHRINK_COMPENSATION = (EXPANDED_BOTTOM_BAR_PILL_HEIGHT - COMPACT_BOTTOM_BAR_PILL_HEIGHT) / 2
private const val ALWAYS_SHOWN_BOTTOM_BAR_ITEM_COUNT = 2
private const val MAX_BOTTOM_BAR_ITEM_COUNT = 5
private val BOTTOM_BAR_INPUT_CONFIRM_GAP = 8.dp
private val BOTTOM_BAR_INPUT_CONFIRM_ICON_SIZE = 20.dp
private const val BOTTOM_BAR_INPUT_DISABLED_ALPHA = 0.4f
private val BOTTOM_BAR_INPUT_CAPTION_GAP = 8.dp
private const val BOTTOM_BAR_INPUT_CAPTION_ALPHA = 0.7f

private sealed interface BottomBarMode {
    data object Navigation : BottomBarMode
    data object Search : BottomBarMode
    data class Input(val request: BottomBarInputRequest) : BottomBarMode
}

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
    onSearchClick: () -> Unit,
    onMicClick: () -> Unit,
    onAiIconTap: () -> Unit = {},
    isAiEnabled: Boolean = true,
    isDailyNotesEnabled: Boolean = true,
    isMicButtonVisible: Boolean = true,
    isListening: Boolean = false,
    isCompact: Boolean = false,
    isSearchMode: Boolean = false,
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    onCloseSearch: () -> Unit = {},
    inputState: BottomBarInputState? = null
) {
    val defaultContentColor = MaterialTheme.colorScheme.onSurface
    val inputRequest = inputState?.request
    val isTyping = isSearchMode || inputRequest != null
    val barMode = when {
        inputRequest != null -> BottomBarMode.Input(inputRequest)
        isSearchMode -> BottomBarMode.Search
        else -> BottomBarMode.Navigation
    }
    var isSearchReturningFromInput by remember(isSearchMode) { mutableStateOf(false) }
    LaunchedEffect(isSearchMode, inputRequest) {
        if (isSearchMode && inputRequest != null) isSearchReturningFromInput = true
    }
    val keyboardController = LocalSoftwareKeyboardController.current
    val confirmInput = {
        if (inputState?.canConfirm == true) {
            keyboardController?.hide()
            inputState.confirm()
        }
    }

    val barAnimationSpec = tween<Dp>(durationMillis = 350, easing = FastOutSlowInEasing)
    val barSize by animateDpAsState(
        targetValue = if (isCompact && !isTyping) {
            COMPACT_BOTTOM_BAR_PILL_HEIGHT
        } else {
            EXPANDED_BOTTOM_BAR_PILL_HEIGHT
        },
        animationSpec = barAnimationSpec
    )
    val bottomGap by animateDpAsState(
        targetValue = if (isCompact && !isTyping) COMPACT_BOTTOM_BAR_BOTTOM_PADDING else BOTTOM_BAR_BOTTOM_PADDING,
        animationSpec = barAnimationSpec
    )
    val topGap = EXPANDED_BOTTOM_BAR_PILL_HEIGHT + BOTTOM_BAR_BOTTOM_PADDING - barSize - bottomGap
    val horizontalInset by animateDpAsState(
        targetValue = when {
            isTyping -> 0.dp
            isCompact -> 24.dp
            else -> 12.dp
        },
        animationSpec = barAnimationSpec
    )
    val navItemHeight = barSize - 12.dp
    val inputConfirmSpace by animateDpAsState(
        targetValue = if (inputRequest != null) EXPANDED_BOTTOM_BAR_PILL_HEIGHT + BOTTOM_BAR_INPUT_CONFIRM_GAP else 0.dp,
        animationSpec = barAnimationSpec
    )

    val optionalItemsShown = listOf(isDailyNotesEnabled, isAiEnabled, !isDesktopPlatform && isMicButtonVisible).count { isShown -> isShown }
    val shownItemCount = ALWAYS_SHOWN_BOTTOM_BAR_ITEM_COUNT + optionalItemsShown
    val barWidthFraction by animateFloatAsState(
        targetValue = if (isTyping) 1f else shownItemCount.toFloat() / MAX_BOTTOM_BAR_ITEM_COUNT,
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing)
    )

    // The bar only rides the keyboard while searching, and keeps riding it on the way out, so
    // closing search lets it sink back down with the keyboard instead of snapping to the bottom
    // while the keyboard is still on screen. snapshotFlow watches the inset without pulling the
    // per-frame keyboard animation into composition.
    val density = LocalDensity.current
    val keyboardInsets = WindowInsets.ime
    val navigationBarInsets = WindowInsets.navigationBars
    var isFollowingKeyboard by remember { mutableStateOf(false) }
    LaunchedEffect(isTyping) {
        if (isTyping) {
            isFollowingKeyboard = true
        } else {
            snapshotFlow { keyboardInsets.getBottom(density) }.first { it == 0 }
            isFollowingKeyboard = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            // offset, not imePadding: this must move the bar without changing its measured
            // height, which the screens behind it use as their bottom content padding.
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
        AnimatedVisibility(
            visible = currentRoute != Screen.Note.route || inputRequest != null,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = tween(300, easing = FastOutSlowInEasing)
            ) + fadeIn(tween(300)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(300, easing = FastOutSlowInEasing)
            ) + fadeOut(tween(300)),
            modifier = Modifier.fillMaxWidth()
        ) {
            val isMorphing = bottomBarAnimatedVisibilityScope.transition.isRunning
            val shadowElevation by animateDpAsState(
                targetValue = if (isMorphing) EmberrShadowElevation.None else EmberrShadowElevation.Standard,
                animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing)
            )
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    modifier = Modifier
                        .padding(horizontal = horizontalInset)
                        .padding(end = inputConfirmSpace)
                        .fillMaxWidth(barWidthFraction)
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
                        targetState = barMode,
                        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                        modifier = with(sharedTransitionScope) {
                            Modifier
                                .fillMaxSize()
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                                .skipToLookaheadSize()
                        },
                        label = "bottom_bar_search_morph"
                    ) { shownMode ->
                        if (shownMode is BottomBarMode.Search) {
                            BottomBarSearchField(
                                query = searchQuery,
                                onQueryChange = onSearchQueryChange,
                                onCloseClick = {
                                    if (searchQuery.isEmpty()) onCloseSearch() else onSearchQueryChange("")
                                },
                                focusesOnStart = !isSearchReturningFromInput
                            )
                        } else if (shownMode is BottomBarMode.Input && inputState != null) {
                            BottomBarInputField(
                                initialText = shownMode.request.initialText,
                                onTextChange = { typedText -> inputState.text = typedText },
                                placeholder = shownMode.request.placeholder,
                                onDone = confirmInput,
                                onCancel = inputState::cancel
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isDailyNotesEnabled) {
                                    BottomNavItem(
                                        icon = painterResource(Res.drawable.daily),
                                        tooltip = stringResource(Res.string.app_shell_daily_notes),
                                        isSelected = activeTab == Screen.Daily.route,
                                        modifier = Modifier.weight(1f).height(navItemHeight)
                                    ) {
                                        if (currentRoute != Screen.Daily.route) navController.navigate(Screen.Daily.createRoute()) {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                }
                                BottomNavItem(
                                    icon = painterResource(Res.drawable.house),
                                    tooltip = stringResource(Res.string.app_shell_home),
                                    isSelected = activeTab == Screen.Home.route,
                                    modifier = Modifier.weight(1f).height(navItemHeight)
                                ) {
                                    if (currentRoute != Screen.Home.route) navController.navigate(Screen.Home.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                                if (isAiEnabled) {
                                    BottomNavItem(
                                        icon = painterResource(Res.drawable.astroid),
                                        tooltip = stringResource(Res.string.app_shell_ask_ai),
                                        isSelected = false,
                                        modifier = Modifier.weight(1f).height(navItemHeight),
                                        iconModifier = with(sharedTransitionScope) {
                                            Modifier.sharedElement(
                                                sharedContentState = rememberSharedContentState(key = "aiIcon"),
                                                animatedVisibilityScope = bottomBarAnimatedVisibilityScope,
                                                boundsTransform = { _, _ -> tween(durationMillis = 300, easing = FastOutSlowInEasing) }
                                            )
                                        },
                                        onClick = onAiIconTap
                                    )
                                }
                                BottomNavItem(
                                    icon = painterResource(Res.drawable.search),
                                    tooltip = stringResource(Res.string.app_shell_search),
                                    isSelected = false,
                                    modifier = Modifier.weight(1f).height(navItemHeight),
                                    onClick = onSearchClick
                                )
                                if (!isDesktopPlatform && isMicButtonVisible) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isListening) defaultContentColor else Color.Transparent,
                                        contentColor = if (isListening) MaterialTheme.colorScheme.background else defaultContentColor.copy(alpha = 0.6f),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(navItemHeight)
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
                        }
                    }
                }

                AnimatedContent(
                    targetState = inputRequest,
                    transitionSpec = {
                        (fadeIn(tween(durationMillis = 200, delayMillis = 100)) +
                            slideInVertically(tween(durationMillis = 350, easing = FastOutSlowInEasing)) { height -> height / 2 }) togetherWith
                            fadeOut(tween(150)) using SizeTransform(clip = false)
                    },
                    contentAlignment = Alignment.BottomStart,
                    modifier = Modifier.align(Alignment.TopStart).placedAbove(BOTTOM_BAR_INPUT_CAPTION_GAP),
                    label = "bottom_bar_input_caption"
                ) { shownRequest ->
                    if (shownRequest != null) BottomBarInputCaption(shownRequest.caption(), hazeState)
                }

                AnimatedVisibility(
                    visible = inputRequest != null,
                    enter = fadeIn(tween(200)) + scaleIn(tween(durationMillis = 350, easing = FastOutSlowInEasing), initialScale = 0.4f),
                    exit = fadeOut(tween(150)) + scaleOut(tween(durationMillis = 250, easing = FastOutSlowInEasing), targetScale = 0.4f),
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    val canConfirm = inputState?.canConfirm == true
                    Box(
                        modifier = Modifier
                            .size(EXPANDED_BOTTOM_BAR_PILL_HEIGHT)
                            .stillPaperGrain(CircleShape, holdsStill = true)
                            .emberrBorder(CircleShape)
                            .customEmberrShadow(CircleShape, elevation = EmberrShadowElevation.Standard)
                            .clip(CircleShape)
                            .emberrBlur(hazeState, EmberrBlur.Regular)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = NoRippleIndicationNodeFactory,
                                enabled = canConfirm,
                                onClick = confirmInput
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(Res.drawable.check),
                            contentDescription = inputRequest?.confirmDescription,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(BOTTOM_BAR_INPUT_CONFIRM_ICON_SIZE)
                                .alpha(if (canConfirm) 1f else BOTTOM_BAR_INPUT_DISABLED_ALPHA)
                        )
                    }
                }
            }
        }
    }
}

private fun Modifier.placedAbove(gap: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    layout(placeable.width, 0) { placeable.place(0, -placeable.height - gap.roundToPx()) }
}

@Composable
private fun BottomBarInputCaption(caption: String, hazeState: HazeState) {
    Text(
        text = caption,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = BOTTOM_BAR_INPUT_CAPTION_ALPHA),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .emberrBorder(CircleShape)
            .clip(CircleShape)
            .emberrBlur(hazeState, EmberrBlur.Regular)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

@Composable
private fun BottomBarInputField(
    initialText: String,
    onTextChange: (String) -> Unit,
    placeholder: String,
    onDone: () -> Unit,
    onCancel: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    var fieldValue by remember { mutableStateOf(TextFieldValue(initialText, TextRange(initialText.length))) }
    val cancelLabel = stringResource(Res.string.common_cancel)

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
        keyboardController?.show()
    }

    Row(
        modifier = Modifier.fillMaxSize().padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicTextField(
            value = fieldValue,
            onValueChange = { newValue ->
                fieldValue = newValue
                onTextChange(newValue.text)
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.primary),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            modifier = Modifier.weight(1f).focusRequester(focusRequester),
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (fieldValue.text.isEmpty()) {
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
        IconTooltip(text = cancelLabel, position = IconTooltipPosition.Above) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(remember { MutableInteractionSource() }, null, onClick = onCancel),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(Res.drawable.x),
                    contentDescription = cancelLabel,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
internal fun BottomBarSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onCloseClick: () -> Unit,
    placeholder: String = stringResource(Res.string.app_shell_search_anything),
    isSearchIconVisible: Boolean = true,
    focusesOnStart: Boolean = true
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    // Runs once when the field enters the composition, which is exactly when search mode opens -
    // asking for focus here is what raises the keyboard, and the keyboard inset then lifts the bar.
    LaunchedEffect(Unit) {
        if (!focusesOnStart) return@LaunchedEffect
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

@Composable
private fun BottomNavItem(
    icon: Painter,
    tooltip: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bgColor = when {
        isSelected -> MaterialTheme.colorScheme.surface
        else -> Color.Transparent
    }
    val iconColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(0.6f)

    Surface(
        shape = CircleShape,
        color = bgColor,
        contentColor = iconColor,
        border = BorderStroke(1.dp, Color.Transparent),
        modifier = modifier
            .clip(CircleShape)
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClick)
    ) {
        IconTooltip(text = tooltip, position = IconTooltipPosition.Above) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(20.dp).then(iconModifier))
            }
        }
    }
}