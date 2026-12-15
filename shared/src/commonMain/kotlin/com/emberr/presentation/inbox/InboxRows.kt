package com.emberr.presentation.inbox

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.inbox.InboxEntry
import com.emberr.domain.inbox.InboxReminder
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.visuals.orHighContrastLine
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.archive
import emberr.shared.generated.resources.inbox
import emberr.shared.generated.resources.inbox_archive
import emberr.shared.generated.resources.inbox_mark_read
import emberr.shared.generated.resources.inbox_mark_unread
import emberr.shared.generated.resources.inbox_move_to_inbox
import emberr.shared.generated.resources.mail
import emberr.shared.generated.resources.mail_open
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

internal val HORIZONTAL_PADDING = 16.dp
internal val UNREAD_DOT_SIZE = 7.dp
private val ROW_ICON_SIZE = 20.dp
private val ROW_ICON_GAP = 12.dp
private val ROW_HOVER_ACTION_SIZE = 24.dp
private val ROW_HOVER_ACTION_SPACING = 2.dp
private val ROW_HOVER_PILL_PADDING = 4.dp
private val RowHoverPillShape = RoundedCornerShape(8.dp)
private const val SWIPE_ACTION_FRACTION = 0.4f

internal class RowAction(val icon: DrawableResource, val label: String, val onClick: () -> Unit)

@Composable
internal fun WithDividerBelow(showsDivider: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier = modifier) {
        content()
        if (showsDivider) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f).orHighContrastLine())
    }
}

@Composable
internal fun LazyItemScope.ArchivableEntry(
    entry: InboxEntry,
    showsDividerBelow: Boolean,
    onSetArchived: (InboxReminder, Boolean) -> Unit,
    onSetRead: (InboxReminder, Boolean) -> Unit,
    row: @Composable (hoverActions: List<RowAction>) -> Unit
) {
    val readAction = when {
        entry.isArchived -> null
        entry.isRead -> RowAction(Res.drawable.mail, stringResource(Res.string.inbox_mark_unread)) { onSetRead(entry.reminder, false) }
        else -> RowAction(Res.drawable.mail_open, stringResource(Res.string.inbox_mark_read)) { onSetRead(entry.reminder, true) }
    }
    val archiveAction = if (entry.isArchived) {
        RowAction(Res.drawable.inbox, stringResource(Res.string.inbox_move_to_inbox)) { onSetArchived(entry.reminder, false) }
    } else {
        RowAction(Res.drawable.archive, stringResource(Res.string.inbox_archive)) { onSetArchived(entry.reminder, true) }
    }
    WithDividerBelow(showsDivider = showsDividerBelow, modifier = Modifier.animateItem()) {
        if (isDesktopPlatform) {
            row(listOfNotNull(readAction, archiveAction))
        } else {
            SwipeRowActions(swipeRightAction = readAction, swipeLeftAction = archiveAction) { row(emptyList()) }
        }
    }
}

@Composable
private fun SwipeRowActions(swipeRightAction: RowAction?, swipeLeftAction: RowAction, content: @Composable () -> Unit) {
    val swipeState = remember {
        SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, positionalThreshold = { totalDistance -> totalDistance * SWIPE_ACTION_FRACTION })
    }
    val scope = rememberCoroutineScope()
    // onDismiss below is created once, so it reads the newest actions through these instead of stale copies.
    val latestSwipeRightAction by rememberUpdatedState(swipeRightAction)
    val latestSwipeLeftAction by rememberUpdatedState(swipeLeftAction)
    val onDismiss: (SwipeToDismissBoxValue) -> Unit = remember {
        { direction ->
            if (direction == SwipeToDismissBoxValue.StartToEnd) {
                latestSwipeRightAction?.onClick?.invoke()
                // Read or unread doesn't always remove the row, so slide it back into place.
                scope.launch { swipeState.reset() }
            } else {
                latestSwipeLeftAction.onClick()
            }
        }
    }
    SwipeToDismissBox(
        state = swipeState,
        onDismiss = onDismiss,
        modifier = Modifier.stretchIntoSidePadding(HORIZONTAL_PADDING),
        enableDismissFromStartToEnd = swipeRightAction != null,
        backgroundContent = {
            val direction = swipeState.dismissDirection
            val shownAction = if (direction == SwipeToDismissBoxValue.StartToEnd) swipeRightAction else swipeLeftAction
            if (direction != SwipeToDismissBoxValue.Settled && shownAction != null) {
                Box(
                    contentAlignment = if (direction == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 20.dp)
                ) {
                    Icon(
                        painter = painterResource(shownAction.icon),
                        contentDescription = shownAction.label,
                        tint = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.size(ROW_ICON_SIZE)
                    )
                }
            }
        }
    ) {
        Box(modifier = Modifier.background(MaterialTheme.colorScheme.background).padding(horizontal = HORIZONTAL_PADDING)) {
            content()
        }
    }
}

// Widens the row past the list's side padding so the swipe color reaches both screen edges.
private fun Modifier.stretchIntoSidePadding(sidePadding: Dp): Modifier = layout { measurable, constraints ->
    val sidePaddingPx = sidePadding.roundToPx()
    val stretchedWidth = constraints.maxWidth + sidePaddingPx * 2
    val placeable = measurable.measure(constraints.copy(minWidth = stretchedWidth, maxWidth = stretchedWidth))
    layout(constraints.maxWidth, placeable.height) {
        placeable.place(-sidePaddingPx, 0)
    }
}

@Composable
internal fun InboxRow(
    icon: DrawableResource,
    title: String,
    detail: String?,
    trailingText: String?,
    isUnread: Boolean,
    onClick: () -> Unit,
    hoverActions: List<RowAction> = emptyList(),
    isTrailingTextOverdue: Boolean = false
) {
    val hoverInteractionSource = remember { MutableInteractionSource() }
    val isHovered by hoverInteractionSource.collectIsHoveredAsState()
    val showsHoverActions = isHovered && hoverActions.isNotEmpty()
    val hoverActionsWidth = if (hoverActions.isEmpty()) {
        0.dp
    } else {
        ROW_HOVER_ACTION_SIZE * hoverActions.size + ROW_HOVER_ACTION_SPACING * (hoverActions.size - 1) + ROW_HOVER_PILL_PADDING * 2
    }
    val showsTrailing = trailingText != null || hoverActions.isNotEmpty()
    InboxRowLayout(
        icon = icon,
        title = title,
        isTitleEmphasized = isUnread,
        onClick = onClick,
        modifier = Modifier.hoverable(hoverInteractionSource),
        trailing = if (showsTrailing) {
            {
                // Keeps room for the hover buttons, so the title doesn't jump when they appear.
                Box(contentAlignment = Alignment.CenterEnd, modifier = Modifier.widthIn(min = hoverActionsWidth)) {
                    // Hidden instead of removed while hovering, so the row keeps the same width.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.alpha(if (showsHoverActions) 0f else 1f)
                    ) {
                        trailingText?.let { text ->
                            Text(
                                text = text,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isTrailingTextOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                maxLines = 1
                            )
                        }
                        if (isUnread) {
                            Box(modifier = Modifier.size(UNREAD_DOT_SIZE).background(MaterialTheme.colorScheme.primary, CircleShape))
                        }
                    }
                    if (showsHoverActions) {
                        Box(
                            contentAlignment = Alignment.CenterEnd,
                            // Sits on top of the hidden time text and may grow wider than it, pinned to the right edge.
                            modifier = Modifier
                                .matchParentSize()
                                .wrapContentSize(align = Alignment.CenterEnd, unbounded = true)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(ROW_HOVER_ACTION_SPACING),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RowHoverPillShape)
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(horizontal = ROW_HOVER_PILL_PADDING)
                            ) {
                                hoverActions.forEach { action -> RowHoverActionButton(action) }
                            }
                        }
                    }
                }
            }
        } else {
            null
        }
    ) {
        detail?.let { shownDetail ->
            Text(
                text = shownDetail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
internal fun InboxRowLayout(
    icon: DrawableResource,
    title: String,
    isTitleEmphasized: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    belowTitle: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 4.dp, vertical = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(ROW_ICON_SIZE)
            )
            Spacer(modifier = Modifier.width(ROW_ICON_GAP))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isTitleEmphasized) FontWeight.Medium else FontWeight.Normal,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            trailing?.let { trailingContent ->
                Spacer(modifier = Modifier.width(16.dp))
                trailingContent()
            }
        }
        Column(modifier = Modifier.padding(start = ROW_ICON_SIZE + ROW_ICON_GAP)) {
            belowTitle()
        }
    }
}

@Composable
private fun RowHoverActionButton(action: RowAction) {
    IconTooltip(text = action.label) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(ROW_HOVER_ACTION_SIZE)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = action.onClick
                )
        ) {
            Icon(
                painter = painterResource(action.icon),
                contentDescription = action.label,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
