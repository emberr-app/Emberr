package com.emberr.presentation.space

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.data.local.room.entity.SpaceEntity
import com.emberr.presentation.home.RenameBottomSheet
import com.emberr.presentation.shared.components.EmberrAlertDialog
import com.emberr.presentation.shared.components.EmberrBottomSheet
import com.emberr.presentation.shared.components.EmberrButtonPrimary
import com.emberr.presentation.shared.components.EmberrButtonSecondary
import com.emberr.presentation.shared.components.EmberrShadowElevation
import com.emberr.presentation.shared.components.NoRippleIndicationNodeFactory
import com.emberr.presentation.shared.components.ReorderRowMoveMillis
import com.emberr.presentation.shared.components.reorderRowMotion
import com.emberr.presentation.shared.components.orHighContrastLine
import com.emberr.presentation.shared.components.shownSpaceName
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.pen_square
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.trash
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_close
import emberr.shared.generated.resources.common_create
import emberr.shared.generated.resources.common_delete
import emberr.shared.generated.resources.space_create_space
import emberr.shared.generated.resources.space_delete_space
import emberr.shared.generated.resources.space_delete_space_message
import emberr.shared.generated.resources.space_delete_space_question
import emberr.shared.generated.resources.space_name_placeholder
import emberr.shared.generated.resources.space_new_space
import emberr.shared.generated.resources.space_new_space_subtitle
import emberr.shared.generated.resources.space_rename_space
import emberr.shared.generated.resources.space_rename_subtitle
import emberr.shared.generated.resources.space_reorder_space
import emberr.shared.generated.resources.space_spaces
import org.jetbrains.compose.resources.stringResource

private val SPACE_ROW_HEIGHT = 48.dp
private val HANDLE_ZONE_WIDTH = 44.dp
private val HANDLE_ICON_SIZE = 20.dp
private val ROW_SHAPE = RoundedCornerShape(12.dp)

private const val ACTIVE_ROW_ALPHA = 0.11f
private const val MOVING_ROW_ALPHA = 0.18f

private val RowColorSpec = tween<Color>(durationMillis = 160, easing = FastOutSlowInEasing)

@Composable
fun SpaceOptionsSheets(
    expanded: Boolean,
    spaces: List<SpaceEntity>,
    activeSpaceId: String,
    onDismiss: () -> Unit,
    onOpenSpace: (String) -> Unit,
    onReorderSpaces: (List<String>) -> Unit,
    onCreateSpace: (String) -> Unit,
    onRenameSpace: (String) -> Unit,
    onDeleteSpace: () -> Unit
) {
    var showCreateSheet by remember { mutableStateOf(false) }
    var showRenameSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val activeSpaceName = shownSpaceName(spaces.firstOrNull { it.spaceId == activeSpaceId }?.displayName.orEmpty())

    EmberrBottomSheet(expanded = expanded, onDismiss = onDismiss, title = stringResource(Res.string.space_spaces)) { closeAnd ->
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {

            SpaceSheetRow(
                text = stringResource(Res.string.space_create_space),
                icon = painterResource(Res.drawable.plus)
            ) { closeAnd { showCreateSheet = true } }

            SpaceSheetRow(
                text = stringResource(Res.string.space_rename_space),
                icon = painterResource(Res.drawable.pen_square)
            ) { closeAnd { showRenameSheet = true } }

            SpaceSheetRow(
                text = stringResource(Res.string.space_delete_space),
                icon = painterResource(Res.drawable.trash),
                isDestructive = true,
                enabled = spaces.size > 1
            ) { closeAnd { showDeleteConfirm = true } }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f).orHighContrastLine()
            )

            SpaceReorderList(
                spaces = spaces,
                activeSpaceId = activeSpaceId,
                onOpenSpace = { spaceId -> closeAnd { onOpenSpace(spaceId) } },
                onReorderSpaces = onReorderSpaces
            )

            EmberrButtonPrimary(
                text = stringResource(Res.string.common_close),
                onClick = { closeAnd { } },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            )
        }
    }

    RenameBottomSheet(
        expanded = showCreateSheet,
        currentName = "",
        onDismiss = { showCreateSheet = false },
        onRename = { name -> showCreateSheet = false; onCreateSpace(name) },
        title = stringResource(Res.string.space_new_space),
        subtitle = stringResource(Res.string.space_new_space_subtitle),
        confirmLabel = stringResource(Res.string.common_create),
        placeholder = stringResource(Res.string.space_name_placeholder)
    )

    RenameBottomSheet(
        expanded = showRenameSheet,
        currentName = activeSpaceName,
        onDismiss = { showRenameSheet = false },
        onRename = { name -> showRenameSheet = false; onRenameSpace(name) },
        title = stringResource(Res.string.space_rename_space),
        subtitle = stringResource(Res.string.space_rename_subtitle),
        placeholder = stringResource(Res.string.space_name_placeholder)
    )

    if (showDeleteConfirm) {
        EmberrAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = stringResource(Res.string.space_delete_space_question, activeSpaceName)
        ) {
            Text(
                text = stringResource(Res.string.space_delete_space_message),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EmberrButtonSecondary(
                    text = stringResource(Res.string.common_cancel),
                    onClick = { showDeleteConfirm = false },
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { showDeleteConfirm = false; onDeleteSpace() },
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = EmberrShadowElevation.None)
                ) {
                    Text(text = stringResource(Res.string.common_delete), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
private fun SpaceReorderList(
    spaces: List<SpaceEntity>,
    activeSpaceId: String,
    onOpenSpace: (String) -> Unit,
    onReorderSpaces: (List<String>) -> Unit
) {
    val density = LocalDensity.current
    val rowHeightPx = with(density) { SPACE_ROW_HEIGHT.toPx() }
    val handleZoneWidthPx = with(density) { HANDLE_ZONE_WIDTH.toPx() }
    val settleScope = rememberCoroutineScope()

    var draggedFromIndex by remember { mutableStateOf(-1) }
    var draggedToIndex by remember { mutableStateOf(-1) }
    var draggedSpaceId by remember { mutableStateOf<String?>(null) }
    var dragRemainderPx by remember { mutableFloatStateOf(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    var pendingOrder by remember { mutableStateOf<List<String>?>(null) }

    val orderedSpaces = pendingOrder
        ?.let { ids -> ids.mapNotNull { id -> spaces.firstOrNull { it.spaceId == id } } }
        ?: spaces

    LaunchedEffect(spaces) {
        val pendingIds = pendingOrder ?: return@LaunchedEffect
        val currentIds = spaces.map { it.spaceId }
        if (currentIds == pendingIds || currentIds.toSet() != pendingIds.toSet()) {
            pendingOrder = null
        }
    }

    val displayedSpaces = if (draggedFromIndex >= 0 && draggedToIndex >= 0) {
        orderedSpaces.toMutableList().apply { add(draggedToIndex, removeAt(draggedFromIndex)) }
    } else {
        orderedSpaces
    }

    fun startDragging(spaceId: String) {
        settleJob?.cancel()
        draggedSpaceId = spaceId
        dragRemainderPx = 0f
    }

    fun settleDraggedRow() {
        settleJob = settleScope.launch {
            animate(dragRemainderPx, 0f, animationSpec = tween(ReorderRowMoveMillis)) { value, _ -> dragRemainderPx = value }
            draggedSpaceId = null
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().pointerInput(orderedSpaces) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val startIndex = (down.position.y / rowHeightPx).toInt()
                if (startIndex !in orderedSpaces.indices) return@awaitEachGesture

                val startedOnHandle = down.position.x <= handleZoneWidthPx
                var travelledY = 0f
                var isReordering = false

                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull() ?: break

                    if (change.changedToUp()) {
                        if (!isReordering) {
                            onOpenSpace(orderedSpaces[startIndex].spaceId)
                        } else if (draggedToIndex >= 0 && draggedToIndex != startIndex) {
                            val reordered = orderedSpaces.toMutableList()
                                .apply { add(draggedToIndex, removeAt(startIndex)) }
                            val reorderedIds = reordered.map { it.spaceId }
                            pendingOrder = reorderedIds
                            onReorderSpaces(reorderedIds)
                        }
                        break
                    }

                    travelledY += change.positionChange().y

                    if (!isReordering && abs(travelledY) > viewConfiguration.touchSlop) {
                        if (!startedOnHandle) break
                        isReordering = true
                        draggedFromIndex = startIndex
                        startDragging(orderedSpaces[startIndex].spaceId)
                    }

                    if (isReordering) {
                        change.consume()
                        val keptInsideList = travelledY.coerceIn(
                            -startIndex * rowHeightPx,
                            (orderedSpaces.lastIndex - startIndex) * rowHeightPx
                        )
                        val slotsMoved = (keptInsideList / rowHeightPx).roundToInt()
                        draggedToIndex = startIndex + slotsMoved
                        dragRemainderPx = keptInsideList - slotsMoved * rowHeightPx
                    }
                }

                draggedFromIndex = -1
                draggedToIndex = -1
                if (isReordering) settleDraggedRow()
            }
        }
    ) {
        displayedSpaces.forEachIndexed { index, space ->
            key(space.spaceId) {
                SpaceRow(
                    displayName = shownSpaceName(space.displayName),
                    isActive = space.spaceId == activeSpaceId,
                    isBeingMoved = space.spaceId == draggedSpaceId,
                    modifier = Modifier.reorderRowMotion(
                        index = index,
                        rowHeightPx = rowHeightPx,
                        isDragged = space.spaceId == draggedSpaceId,
                        draggedOffsetPx = { dragRemainderPx }
                    )
                )
            }
        }
    }
}

@Composable
private fun SpaceRow(displayName: String, isActive: Boolean, isBeingMoved: Boolean, modifier: Modifier = Modifier) {
    val backgroundColor by animateColorAsState(
        when {
            isBeingMoved -> MaterialTheme.colorScheme.onSurface.copy(alpha = MOVING_ROW_ALPHA)
            isActive -> MaterialTheme.colorScheme.onSurface.copy(alpha = ACTIVE_ROW_ALPHA)
            else -> Color.Transparent
        },
        RowColorSpec,
        label = "space_row_background"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(SPACE_ROW_HEIGHT)
            .clip(ROW_SHAPE)
            .then(if (isBeingMoved) Modifier.background(MaterialTheme.colorScheme.surface) else Modifier)
            .background(backgroundColor),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.width(HANDLE_ZONE_WIDTH).height(SPACE_ROW_HEIGHT),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.DragIndicator,
                contentDescription = stringResource(Res.string.space_reorder_space),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                modifier = Modifier.size(HANDLE_ICON_SIZE)
            )
        }

        Text(
            text = displayName,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 12.dp)
        )
    }
}

@Composable
private fun SpaceSheetRow(
    text: String,
    icon: Painter,
    isDestructive: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val baseColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val contentColor = if (enabled) baseColor else baseColor.copy(alpha = 0.38f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = NoRippleIndicationNodeFactory,
                enabled = enabled,
                onClick = onClick
            )
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(text = text, style = MaterialTheme.typography.bodyLarge, color = contentColor)
    }
}
