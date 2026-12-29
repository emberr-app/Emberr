// One tab of the desktop tab bar: its icon, title, close button, shape and mouse actions.
package com.emberr.presentation.desktop.tabs

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.zIndex
import com.emberr.domain.repository.NoteRepository
import com.emberr.presentation.shared.components.input.IconTooltip
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.desktop_close_tab
import emberr.shared.generated.resources.desktop_split_view
import emberr.shared.generated.resources.sidebar
import emberr.shared.generated.resources.x
import kotlinx.datetime.LocalDate
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

internal val TAB_HEIGHT = 40.dp
internal val TAB_CORNER_RADIUS = 10.dp
private val HOVER_INSET = 2.dp
private val HOVER_BOTTOM_INSET = 4.dp
private val HOVER_CORNER_RADIUS = 8.dp
internal val TAB_CONTENT_START_PADDING = 12.dp
internal val TAB_CONTENT_END_PADDING = 6.dp
internal val TAB_CONTENT_GAP = 8.dp
private val SPLIT_ICON_SIZE = 14.dp
private val CLOSE_BUTTON_SIZE = 24.dp
private val CLOSE_ICON_SIZE = 12.dp
private val CloseButtonShape = RoundedCornerShape(6.dp)

internal const val INACTIVE_TEXT_ALPHA = 0.66f
private const val HOVER_ALPHA = 0.06f
private const val CLOSE_HOVER_ALPHA = 0.12f
internal const val ACTIVE_TAB_Z_INDEX = 1f
private const val DRAGGED_TAB_Z_INDEX = 2f

/** One tab with the icon and title of its focused screen, a close button and a right-click menu; dragging it moves it. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
internal fun DesktopTabItem(
    tab: DesktopTab,
    isActive: Boolean,
    isDragged: Boolean,
    width: Dp,
    noteRepository: NoteRepository,
    today: LocalDate,
    shiftFromPlace: () -> Float,
    onSelect: () -> Unit,
    menuActions: TabMenuActions,
    onDragStart: (cursorInWindow: Offset) -> Unit,
    onDrag: (cursorInWindow: Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit
) {
    val pane = tab.splitState.focusedPane ?: return
    val note = noteShownIn(pane, noteRepository)

    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val textColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isActive) 1f else INACTIVE_TEXT_ALPHA)

    val visibleAreaRequester = remember { BringIntoViewRequester() }
    // Scrolls the tab into view when it becomes active, one frame later so a just added tab has its place.
    LaunchedEffect(isActive) {
        if (!isActive) return@LaunchedEffect
        withFrameNanos { }
        visibleAreaRequester.bringIntoView()
    }

    var menuPosition by remember { mutableStateOf<IntOffset?>(null) }

    Box(
        modifier = Modifier
            .zIndex(zIndexOf(isActive = isActive, isDragged = isDragged))
            .offset { IntOffset(x = shiftFromPlace().roundToInt(), y = 0) }
            .bringIntoViewRequester(visibleAreaRequester)
            .size(width = width, height = TAB_HEIGHT)
            .onPointerEvent(PointerEventType.Press, pass = PointerEventPass.Initial) { event ->
                val press = event.changes.first()
                if (event.buttons.isTertiaryPressed) {
                    press.consume()
                    menuActions.close()
                } else if (event.buttons.isSecondaryPressed) {
                    press.consume()
                    menuPosition = press.position.round()
                }
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .selectable(
                    selected = isActive,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Tab,
                    onClick = onSelect
                )
                .reportsDrag(onDragStart = onDragStart, onDrag = onDrag, onDragEnd = onDragEnd, onDragCancel = onDragCancel)
                .tabBackground(isActive = isActive, isHovered = isHovered, isDragged = isDragged)
                .padding(start = TAB_CONTENT_START_PADDING, end = TAB_CONTENT_END_PADDING),
            horizontalArrangement = Arrangement.spacedBy(TAB_CONTENT_GAP),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DesktopTabIcon(pane = pane, note = note, tint = textColor)
            TabTitle(
                title = desktopTabTitle(pane = pane, note = note, today = today),
                isActive = isActive,
                showsFullTitleOnHover = !isDragged,
                color = textColor,
                modifier = Modifier.weight(1f)
            )
            if (tab.splitState.isSplit) {
                Icon(
                    painter = painterResource(Res.drawable.sidebar),
                    contentDescription = stringResource(Res.string.desktop_split_view),
                    tint = textColor,
                    modifier = Modifier.size(SPLIT_ICON_SIZE)
                )
            }
            if (isActive || isHovered) TabCloseButton(tint = textColor, onClick = menuActions.close)
        }
        menuPosition?.let { position ->
            DesktopTabMenu(position = position, actions = menuActions, onDismiss = { menuPosition = null })
        }
    }
}

/** Puts the dragged tab above all others, and the active one above its neighbours. */
private fun zIndexOf(isActive: Boolean, isDragged: Boolean): Float = when {
    isDragged -> DRAGGED_TAB_Z_INDEX
    isActive -> ACTIVE_TAB_Z_INDEX
    else -> 0f
}

/** The title of a tab; when it is cut off, hovering it shows the whole title. */
@Composable
internal fun TabTitle(
    title: String,
    isActive: Boolean,
    showsFullTitleOnHover: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    var isCutOff by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconTooltip(text = if (isCutOff && showsFullTitleOnHover) title else null) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { textLayout ->
                    val hasEllipsis = textLayout.lineCount > 0 && textLayout.isLineEllipsized(0)
                    isCutOff = hasEllipsis || textLayout.hasVisualOverflow
                }
            )
        }
    }
}

/** Reports where in the window the mouse drags a tab. */
@Composable
private fun Modifier.reportsDrag(
    onDragStart: (cursorInWindow: Offset) -> Unit,
    onDrag: (cursorInWindow: Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit
): Modifier {
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)
    var tabCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    /** Turns a position inside the tab into one inside the window. */
    fun inWindow(positionInTab: Offset): Offset = tabCoordinates?.localToWindow(positionInTab) ?: positionInTab

    return this
        .onGloballyPositioned { coordinates -> tabCoordinates = coordinates }
        .pointerInput(Unit) {
            detectDragGestures(
                onDragStart = { position -> currentOnDragStart(inWindow(position)) },
                onDragEnd = { currentOnDragEnd() },
                onDragCancel = { currentOnDragCancel() },
                onDrag = { change, _ ->
                    change.consume()
                    currentOnDrag(inWindow(change.position))
                }
            )
        }
}

/** The small x that closes a tab. */
@Composable
internal fun TabCloseButton(tint: Color, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val hoverColor = MaterialTheme.colorScheme.onSurface.copy(alpha = CLOSE_HOVER_ALPHA)
    Box(
        modifier = Modifier
            .size(CLOSE_BUTTON_SIZE)
            .clip(CloseButtonShape)
            .background(if (isHovered) hoverColor else Color.Transparent)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(Res.drawable.x),
            contentDescription = stringResource(Res.string.desktop_close_tab),
            tint = tint,
            modifier = Modifier.size(CLOSE_ICON_SIZE)
        )
    }
}

/** Joins the active tab to the page below it, and gives a hovered tab a soft rounded fill; a dragged one hides the tabs under it. */
@Composable
internal fun Modifier.tabBackground(isActive: Boolean, isHovered: Boolean, isDragged: Boolean): Modifier {
    val pageColor = MaterialTheme.colorScheme.background
    val barColor = MaterialTheme.colorScheme.surface
    val hoverColor = MaterialTheme.colorScheme.onSurface.copy(alpha = HOVER_ALPHA)
    return drawBehind {
        if (isActive) {
            drawPath(activeTabPath(size, TAB_CORNER_RADIUS.toPx()), pageColor)
        } else if (isHovered || isDragged) {
            val inset = HOVER_INSET.toPx()
            val topLeft = Offset(inset, inset)
            val fillSize = Size(size.width - inset * 2, size.height - inset - HOVER_BOTTOM_INSET.toPx())
            val cornerRadius = CornerRadius(HOVER_CORNER_RADIUS.toPx())
            if (isDragged) drawRoundRect(barColor, topLeft, fillSize, cornerRadius)
            drawRoundRect(hoverColor, topLeft, fillSize, cornerRadius)
        }
    }
}

/** Outlines a tab with round top corners and bottom corners that curve outwards into the page. */
private fun activeTabPath(size: Size, radius: Float): Path = Path().apply {
    val diameter = radius * 2
    moveTo(-radius, size.height)
    arcTo(Rect(-diameter, size.height - diameter, 0f, size.height), 90f, -90f, forceMoveTo = false)
    lineTo(0f, radius)
    arcTo(Rect(0f, 0f, diameter, diameter), 180f, 90f, forceMoveTo = false)
    lineTo(size.width - radius, 0f)
    arcTo(Rect(size.width - diameter, 0f, size.width, diameter), 270f, 90f, forceMoveTo = false)
    lineTo(size.width, size.height - radius)
    arcTo(Rect(size.width, size.height - diameter, size.width + diameter, size.height), 180f, -90f, forceMoveTo = false)
    close()
}
