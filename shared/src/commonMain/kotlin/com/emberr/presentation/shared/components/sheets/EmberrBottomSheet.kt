// The shared bottom sheet and its header.
package com.emberr.presentation.shared.components.sheets

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.emberr.domain.util.system.isDesktopPlatform
import androidx.compose.ui.graphics.painter.Painter
import com.emberr.presentation.shared.components.buttons.NoRippleIndicationNodeFactory
import com.emberr.presentation.shared.components.buttons.PlainIconButton
import com.emberr.presentation.shared.components.input.KmpBackHandler
import com.emberr.presentation.shared.components.layout.EmberrTopHeaderBar
import com.emberr.presentation.shared.components.layout.topHeaderBarPadding
import com.emberr.presentation.shared.components.menus.DesktopSubmenuCoordinator
import com.emberr.presentation.shared.components.menus.LocalDesktopSubmenuCoordinator
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.visuals.LocalEmberrBlurSource
import com.emberr.presentation.shared.components.visuals.emberrBlur
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.components.visuals.emberrSoftBorderColor
import com.emberr.presentation.shared.components.visuals.orHighContrastLine
import com.emberr.presentation.shared.stableStatusBarsPadding
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.ui.theme.PaperTextureBox
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds
import kotlin.math.abs

private val BottomSheetCornerRadius = 26.dp
internal val BottomSheetShape = RoundedCornerShape(topEnd = BottomSheetCornerRadius, topStart = BottomSheetCornerRadius)
private val FloatingBottomSheetShape = RoundedCornerShape(BottomSheetCornerRadius)
private val FloatingBottomSheetEdgeGap = 12.dp
private val FloatingDialogShape = RoundedCornerShape(22.dp)
private val FloatingDialogMaxWidth = 480.dp
private val SheetHorizontalPadding = 20.dp
private val SheetHeaderTopPadding = 28.dp
private val DesktopSheetHeaderWithActionTopPadding = 16.dp
private val SheetHeaderBottomPadding = if (isDesktopPlatform) 16.dp else 20.dp
private val SheetDividerGap = 10.dp
private const val SheetCardBlurZIndex = 3f
private val SheetHeaderFadeOverhang = 24.dp
private val FloatingDialogContentMaxHeight = 560.dp
private val SheetIconSpacing = 8.dp
private val SheetContentBottomPadding = 20.dp

val LocalDialogWindowTitleBar = compositionLocalOf<(@Composable () -> Unit)?> { null }

/** The height a sheet's header covers, and how its content reports that it is scrolled. */
class EmberrSheetHeaderSpace(val height: Dp, val onContentScrolledChange: (Boolean) -> Unit)

val LocalEmberrSheetHeaderSpace = compositionLocalOf<EmberrSheetHeaderSpace?> { null }

/** Keeps the content clear of the bottom edge and the navigation bar. */
private fun Modifier.emberrSheetBottomPadding(): Modifier = this.navigationBarsPadding().padding(bottom = SheetContentBottomPadding)

/** Draws the content centered on its line without making the line taller. */
private fun Modifier.addsNoHeight(): Modifier = this.layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    layout(placeable.width, 0) { placeable.place(0, -placeable.height / 2) }
}

/** Tells the sheet when a list that scrolls by itself is scrolled, so the header background can fade in. */
@Composable
fun ReportSheetContentScrolled(state: ScrollableState) {
    val headerSpace = LocalEmberrSheetHeaderSpace.current ?: return
    // Passes on each change between scrolled and not scrolled.
    LaunchedEffect(state, headerSpace) {
        snapshotFlow { state.canScrollBackward }.collect { isScrolled -> headerSpace.onContentScrolledChange(isScrolled) }
    }
}

/** Scrolls a focused field just far enough to be fully visible, so a short sheet is never dragged off the bottom while typing. */
@OptIn(ExperimentalFoundationApi::class)
internal object SheetBringIntoViewSpec : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val leadingEdge = offset
        val trailingEdge = offset + size
        val bottomDelta = trailingEdge - containerSize
        return when {
            leadingEdge >= 0f && trailingEdge <= containerSize -> 0f
            leadingEdge < 0f && trailingEdge > containerSize -> 0f
            abs(leadingEdge) < abs(bottomDelta) -> leadingEdge
            else -> bottomDelta
        }
    }
}

private val KeepLeftoverUpwardFlingAwayFromSheet = object : NestedScrollConnection {
    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
        if (available.y < 0f) available else Velocity.Zero
}

/** Keeps a scroll that began in the content from dragging the sheet once the content reaches its end. */
private class KeepScrolledContentAwayFromSheet : NestedScrollConnection {
    private var contentScrolledDuringGesture = false

    /** Forgets the last gesture, so the next one can drag the sheet again. */
    fun startNewGesture() {
        contentScrolledDuringGesture = false
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput && consumed.y != 0f) contentScrolledDuringGesture = true
        return if (contentScrolledDuringGesture) available else Offset.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        val keepsFling = contentScrolledDuringGesture
        contentScrolledDuringGesture = false
        return if (keepsFling) available else Velocity.Zero
    }
}

/** The color of a sheet's card in the light and the dark theme. */
@Composable
internal fun sheetCardColor(): Color = if (LocalAppIsDark.current) {
    MaterialTheme.colorScheme.surface
} else {
    MaterialTheme.colorScheme.background
}

/** Fills the card of a sheet with its color. */
@Composable
private fun Modifier.sheetCardBackground(): Modifier = this.background(sheetCardColor())

/** The button at the end of a sheet's header. */
class EmberrBottomSheetAction(
    val icon: Painter,
    val contentDescription: String,
    val tint: Color? = null,
    val tooltip: String? = null,
    val closesSheet: Boolean = false,
    val onClick: () -> Unit
)

/** The app's sheet: it comes from the bottom on phones and shows as a dialog on desktop. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun EmberrBottomSheet(
    expanded: Boolean,
    onDismiss: () -> Unit,
    title: String? = null,
    subtitle: String? = null,
    headerAction: EmberrBottomSheetAction? = null,
    contentHorizontalPadding: Dp = SheetHorizontalPadding,
    isDismissible: Boolean = true,
    desktopMaxWidth: Dp = FloatingDialogMaxWidth,
    scrollsContent: Boolean = true,
    floats: Boolean = false,
    desktopSubmenusOpenBesideCard: Boolean = false,
    content: @Composable ColumnScope.(closeAnd: (() -> Unit) -> Unit) -> Unit
) {
    val showsSheet = if (isDesktopPlatform) expanded else rememberShowAfterKeyboardCloses(isRequested = expanded)
    if (!showsSheet) return

    CompositionLocalProvider(LocalBringIntoViewSpec provides SheetBringIntoViewSpec) {
        if (isDesktopPlatform) {
            EmberrFloatingDialog(
                onDismiss = onDismiss,
                title = title,
                subtitle = subtitle,
                headerAction = headerAction,
                contentHorizontalPadding = contentHorizontalPadding,
                isDismissible = isDismissible,
                maxWidth = desktopMaxWidth,
                scrollsContent = scrollsContent,
                submenusOpenBesideCard = desktopSubmenusOpenBesideCard,
                content = content
            )
        } else {
            EmberrModalBottomSheet(
                onDismiss = onDismiss,
                title = title,
                subtitle = subtitle,
                headerAction = headerAction,
                contentHorizontalPadding = contentHorizontalPadding,
                isDismissible = isDismissible,
                scrollsContent = scrollsContent,
                floats = floats,
                content = content
            )
        }
    }
}

/** Shows the sheet as a dialog in the middle of the window, for desktop. */
@Composable
private fun EmberrFloatingDialog(
    onDismiss: () -> Unit,
    title: String?,
    subtitle: String?,
    headerAction: EmberrBottomSheetAction? = null,
    contentHorizontalPadding: Dp,
    isDismissible: Boolean,
    maxWidth: Dp,
    scrollsContent: Boolean,
    submenusOpenBesideCard: Boolean,
    content: @Composable ColumnScope.(closeAnd: (() -> Unit) -> Unit) -> Unit
) {
    /** Runs an action and closes the dialog. */
    fun closeAnd(action: () -> Unit) {
        action()
        onDismiss()
    }

    val blurSource = LocalEmberrBlurSource.current
    val surfaceColor = MaterialTheme.colorScheme.surface
    val dialogContentHazeState = remember { HazeState() }
    val dialogWindowTitleBar = LocalDialogWindowTitleBar.current
    val hasHeader = title != null || subtitle != null
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerHeight = if (hasHeader) with(LocalDensity.current) { headerHeightPx.toDp() } else 0.dp
    val contentScrollState = rememberScrollState()
    var isSelfScrollingContentScrolled by remember { mutableStateOf(false) }
    val headerFadeAlpha by remember(scrollsContent) {
        derivedStateOf {
            val isScrolled = if (scrollsContent) contentScrollState.value > 0 else isSelfScrollingContentScrolled
            if (isScrolled) 1f else 0f
        }
    }
    val headerSpace = remember(headerHeight) {
        EmberrSheetHeaderSpace(height = headerHeight, onContentScrolledChange = { isScrolled -> isSelfScrollingContentScrolled = isScrolled })
    }
    val contentTopPadding = if (scrollsContent) headerHeight else 0.dp
    val cardSubmenuCoordinator = remember { DesktopSubmenuCoordinator() }
    val submenuCoordinator = if (submenusOpenBesideCard) cardSubmenuCoordinator else LocalDesktopSubmenuCoordinator.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = isDismissible,
            dismissOnClickOutside = isDismissible,
            usePlatformDefaultWidth = false
        )
    ) {
        PaperTextureBox(
            modifier = Modifier
                .widthIn(max = maxWidth)
                .fillMaxWidth(0.9f)
                .onGloballyPositioned { cardSubmenuCoordinator.menuCoordinates = it }
                .emberrBorder(FloatingDialogShape, color = emberrSoftBorderColor)
                .clip(FloatingDialogShape)
                .then(
                    if (blurSource != null) {
                        Modifier.emberrBlur(
                            blurSource,
                            EmberrBlur.Thick.copy(tints = listOf(HazeTint(surfaceColor.copy(alpha = 0.92f))))
                        )
                    } else {
                        Modifier.background(surfaceColor)
                    }
                )
        ) {
            dialogWindowTitleBar?.invoke()
            CompositionLocalProvider(
                LocalEmberrBlurSource provides dialogContentHazeState,
                LocalDesktopSubmenuCoordinator provides submenuCoordinator
            ) {
                Box(modifier = Modifier.fillMaxWidth().imePadding()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = FloatingDialogContentMaxHeight + headerHeight)
                            .hazeSource(state = dialogContentHazeState)
                            .then(if (scrollsContent) Modifier.verticalScroll(contentScrollState) else Modifier)
                            .padding(top = contentTopPadding)
                            .then(if (scrollsContent) Modifier.emberrSheetBottomPadding() else Modifier)
                            .padding(horizontal = contentHorizontalPadding)
                    ) {
                        CompositionLocalProvider(LocalEmberrSheetHeaderSpace provides headerSpace.takeUnless { scrollsContent }) {
                            content { action -> closeAnd(action) }
                        }
                    }

                    if (hasHeader) {
                        EmberrSheetHeader(
                            title = title,
                            subtitle = subtitle,
                            headerAction = headerAction,
                            cardColor = surfaceColor,
                            hazeState = dialogContentHazeState,
                            fadeAlpha = headerFadeAlpha,
                            headerHeight = headerHeight,
                            onActionClick = { action -> if (action.closesSheet) closeAnd(action.onClick) else action.onClick() },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .onSizeChanged { size -> headerHeightPx = size.height }
                        )
                    }
                }
            }
        }
    }
}

/** Shows the sheet from the bottom of the screen, for phones. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EmberrModalBottomSheet(
    onDismiss: () -> Unit,
    title: String?,
    subtitle: String?,
    headerAction: EmberrBottomSheetAction? = null,
    contentHorizontalPadding: Dp,
    isDismissible: Boolean,
    scrollsContent: Boolean,
    floats: Boolean,
    content: @Composable ColumnScope.(closeAnd: (() -> Unit) -> Unit) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val latestIsDismissible by rememberUpdatedState(isDismissible)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { newValue -> newValue != SheetValue.Hidden || latestIsDismissible }
    )
    val nonScrollingAreaDragRelay = rememberScrollableState { 0f }
    val keepScrolledContentAwayFromSheet = remember { KeepScrolledContentAwayFromSheet() }
    val sheetContentHazeState = remember { HazeState() }
    val screenBlurSource = LocalEmberrBlurSource.current
    val hasHeader = title != null || subtitle != null
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerHeight = if (hasHeader) with(LocalDensity.current) { headerHeightPx.toDp() } else 0.dp
    val contentScrollState = rememberScrollState()
    var isSelfScrollingContentScrolled by remember { mutableStateOf(false) }
    val headerFadeAlpha by remember(scrollsContent) {
        derivedStateOf {
            val isScrolled = if (scrollsContent) contentScrollState.value > 0 else isSelfScrollingContentScrolled
            if (isScrolled) 1f else 0f
        }
    }
    val headerSpace = remember(headerHeight) {
        EmberrSheetHeaderSpace(height = headerHeight, onContentScrolledChange = { isScrolled -> isSelfScrollingContentScrolled = isScrolled })
    }
    val contentTopPadding = if (scrollsContent) headerHeight else 0.dp

    /** Slides the sheet away, then runs an action. */
    fun closeAnd(action: () -> Unit) {
        // Waits for the slide, but never long enough to hold up the action.
        coroutineScope.launch {
            try {
                kotlinx.coroutines.withTimeoutOrNull(250.milliseconds) {
                    sheetState.hide()
                }
            } finally {
                action()
                onDismiss()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets(0) },
        containerColor = Color.Transparent,
        shape = RoundedCornerShape(0.dp),
        scrimColor = Color.Black.copy(alpha = 0.32f),
        dragHandle = null,
        properties = ModalBottomSheetProperties(
            shouldDismissOnBackPress = false
        )
    ) {
        IgnoreKeyboardWhileAnotherSheetIsFocused()
        KmpBackHandler(enabled = true) {
            if (!latestIsDismissible) return@KmpBackHandler
            // Slides the sheet away before it is removed.
            coroutineScope.launch {
                try {
                    kotlinx.coroutines.withTimeoutOrNull(250.milliseconds) {
                        sheetState.hide()
                    }
                } finally {
                    onDismiss()
                }
            }
        }

        // card
        PaperTextureBox(
            modifier = Modifier
                .nestedScroll(KeepLeftoverUpwardFlingAwayFromSheet)
                .nestedScroll(keepScrolledContentAwayFromSheet)
                .pointerInput(keepScrolledContentAwayFromSheet) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        keepScrolledContentAwayFromSheet.startNewGesture()
                    }
                }
                .scrollable(
                    state = nonScrollingAreaDragRelay,
                    orientation = Orientation.Vertical
                )
                .stableStatusBarsPadding()
                .fillMaxWidth()
                .then(
                    if (floats) {
                        Modifier
                            .navigationBarsPadding()
                            .padding(start = FloatingBottomSheetEdgeGap, end = FloatingBottomSheetEdgeGap, bottom = FloatingBottomSheetEdgeGap)
                    } else {
                        Modifier
                    }
                )
                .clip(if (floats) FloatingBottomSheetShape else BottomSheetShape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (screenBlurSource != null) Modifier.hazeSource(state = screenBlurSource, zIndex = SheetCardBlurZIndex) else Modifier)
                    .sheetCardBackground()
                    .imePadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .hazeSource(state = sheetContentHazeState)
                        .then(if (scrollsContent) Modifier.verticalScroll(contentScrollState) else Modifier)
                        .padding(top = contentTopPadding)
                        .then(if (scrollsContent) Modifier.emberrSheetBottomPadding() else Modifier)
                        .padding(horizontal = contentHorizontalPadding)
                ) {
                    CompositionLocalProvider(
                        LocalIndication provides NoRippleIndicationNodeFactory,
                        LocalEmberrSheetHeaderSpace provides headerSpace.takeUnless { scrollsContent },
                        LocalEmberrBlurSource provides (screenBlurSource ?: sheetContentHazeState)
                    ) {
                        content { action -> closeAnd(action) }
                    }
                }

                if (hasHeader) {
                    EmberrSheetHeader(
                        title = title,
                        subtitle = subtitle,
                        headerAction = headerAction,
                        cardColor = sheetCardColor(),
                        hazeState = sheetContentHazeState,
                        fadeAlpha = headerFadeAlpha,
                        headerHeight = headerHeight,
                        onActionClick = { action -> if (action.closesSheet) closeAnd(action.onClick) else action.onClick() },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .onSizeChanged { size -> headerHeightPx = size.height }
                    )
                }
            }
        }
    }
}

/** Shows the sheet's title, subtitle and action button above its content. */
@Composable
private fun EmberrSheetHeader(
    title: String?,
    subtitle: String?,
    headerAction: EmberrBottomSheetAction?,
    cardColor: Color,
    hazeState: HazeState,
    fadeAlpha: Float,
    headerHeight: Dp,
    onActionClick: (EmberrBottomSheetAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val headerBlurStyle = EmberrBlur.Regular.copy(
        backgroundColor = cardColor,
        tints = listOf(HazeTint(cardColor.copy(alpha = EmberrBlur.ChromeTintAlpha))),
        fallbackTint = HazeTint(cardColor)
    )
    Column(modifier = modifier.fillMaxWidth()) {
        EmberrTopHeaderBar(
            showBackButton = false,
            reserveBackButtonSpace = false,
            showsBackgroundOnDesktop = false,
            topEdgeFadeAlpha = fadeAlpha,
            topEdgeColor = cardColor,
            topEdgeBlurHeight = headerHeight + SheetHeaderFadeOverhang,
            topEdgeGradientHeight = headerHeight + SheetHeaderFadeOverhang * 2,
            flatFadeHeight = headerHeight + 4.dp,
            hazeState = hazeState,
            hazeStyle = headerBlurStyle,
            applyStatusBarPadding = false,
            contentPadding = topHeaderBarPadding(
                top = if (isDesktopPlatform && headerAction != null) DesktopSheetHeaderWithActionTopPadding else SheetHeaderTopPadding,
                horizontal = SheetHorizontalPadding,
                bottom = SheetHeaderBottomPadding
            ),
            centerContent = {
                Column(modifier = Modifier.weight(1f)) {
                    if (title != null) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            actions = {
                if (headerAction != null) {
                    Box(modifier = if (isDesktopPlatform) Modifier else Modifier.addsNoHeight()) {
                        PlainIconButton(
                            icon = headerAction.icon,
                            contentDescription = headerAction.contentDescription,
                            tint = headerAction.tint ?: MaterialTheme.colorScheme.onSurface,
                            tooltip = headerAction.tooltip,
                            onClick = { onActionClick(headerAction) }
                        )
                    }
                }
            }
        )
        if (!isDesktopPlatform) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = SheetHorizontalPadding).padding(bottom = SheetDividerGap),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f).orHighContrastLine()
            )
        }
    }
}
