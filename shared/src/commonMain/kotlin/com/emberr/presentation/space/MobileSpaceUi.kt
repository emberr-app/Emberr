package com.emberr.presentation.space

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.data.local.room.entity.SpaceEntity
import com.emberr.presentation.shared.components.EmberrAlertDialog
import com.emberr.presentation.shared.components.BottomBarInputRequest
import com.emberr.presentation.shared.components.EmberrButtonSecondary
import com.emberr.presentation.shared.components.LocalBottomBarInput
import com.emberr.presentation.shared.components.EmberrMobileMenu
import com.emberr.presentation.shared.components.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.MobileMenuAnchor
import com.emberr.presentation.shared.components.mobileMenuDragOption
import com.emberr.presentation.shared.components.EmberrShadowElevation
import com.emberr.presentation.shared.components.reorderGestures
import com.emberr.presentation.shared.components.reorderRowMotion
import com.emberr.presentation.shared.components.rememberRowReorderState
import com.emberr.presentation.shared.components.orHighContrastLine
import com.emberr.presentation.shared.components.shownSpaceName
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.pen_square
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.trash
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_create
import emberr.shared.generated.resources.common_delete
import emberr.shared.generated.resources.common_save
import emberr.shared.generated.resources.space_create_space
import emberr.shared.generated.resources.space_delete_space
import emberr.shared.generated.resources.space_delete_space_message
import emberr.shared.generated.resources.space_delete_space_question
import emberr.shared.generated.resources.space_name_placeholder
import emberr.shared.generated.resources.space_new_space
import emberr.shared.generated.resources.space_rename_space
import emberr.shared.generated.resources.space_rename_space_named
import emberr.shared.generated.resources.space_reorder_space
import org.jetbrains.compose.resources.stringResource

private val SPACE_ROW_HEIGHT = 48.dp
private val HANDLE_ZONE_WIDTH = 44.dp
private val HANDLE_ICON_SIZE = 20.dp
private val ROW_SHAPE = RoundedCornerShape(12.dp)

private const val ACTIVE_ROW_ALPHA = 0.11f
private const val MOVING_ROW_ALPHA = 0.18f
private const val DISABLED_ALPHA = 0.38f

private val RowColorSpec = tween<Color>(durationMillis = 160, easing = FastOutSlowInEasing)

@Composable
fun SpaceOptionsSheets(
    anchor: MobileMenuAnchor,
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
    val bottomBarInput = LocalBottomBarInput.current
    val spaceNamePlaceholder = stringResource(Res.string.space_name_placeholder)
    val createLabel = stringResource(Res.string.common_create)
    val saveLabel = stringResource(Res.string.common_save)
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val activeSpaceName = shownSpaceName(spaces.firstOrNull { it.spaceId == activeSpaceId }?.displayName.orEmpty())

    EmberrMobileMenu(anchor = anchor, expanded = expanded, onDismissRequest = onDismiss) {
        EmberrMobileMenuOption(
            label = stringResource(Res.string.space_create_space),
            icon = { SpaceMenuIcon(painterResource(Res.drawable.plus), MaterialTheme.colorScheme.onSurface) },
            onClick = {
                onDismiss()
                bottomBarInput?.open(
                    BottomBarInputRequest(
                        caption = { stringResource(Res.string.space_new_space) },
                        placeholder = spaceNamePlaceholder,
                        confirmDescription = createLabel,
                        onConfirm = onCreateSpace
                    )
                )
            }
        )
        EmberrMobileMenuOption(
            label = stringResource(Res.string.space_rename_space),
            icon = { SpaceMenuIcon(painterResource(Res.drawable.pen_square), MaterialTheme.colorScheme.onSurface) },
            onClick = {
                onDismiss()
                val spaceName = activeSpaceName
                bottomBarInput?.open(
                    BottomBarInputRequest(
                        caption = { stringResource(Res.string.space_rename_space_named, spaceName) },
                        placeholder = spaceNamePlaceholder,
                        confirmDescription = saveLabel,
                        initialText = activeSpaceName,
                        onConfirm = onRenameSpace
                    )
                )
            }
        )
        val canDeleteSpace = spaces.size > 1
        val deleteColor = MaterialTheme.colorScheme.error.copy(alpha = if (canDeleteSpace) 1f else DISABLED_ALPHA)
        EmberrMobileMenuOption(
            label = stringResource(Res.string.space_delete_space),
            icon = { SpaceMenuIcon(painterResource(Res.drawable.trash), deleteColor) },
            enabled = canDeleteSpace,
            labelColor = MaterialTheme.colorScheme.error,
            onClick = {
                onDismiss()
                showDeleteConfirm = true
            }
        )

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 4.dp, horizontal = 16.dp),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f).orHighContrastLine()
        )

        SpaceReorderList(
            spaces = spaces,
            activeSpaceId = activeSpaceId,
            onOpenSpace = { spaceId ->
                onDismiss()
                onOpenSpace(spaceId)
            },
            onReorderSpaces = onReorderSpaces
        )
    }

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
    val reorder = rememberRowReorderState(estimatedRowHeight = SPACE_ROW_HEIGHT)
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

    Column(
        modifier = Modifier.fillMaxWidth().reorderGestures(
            state = reorder,
            keys = orderedSpaces.map { it.spaceId },
            handleZoneWidth = HANDLE_ZONE_WIDTH,
            onTap = { index -> onOpenSpace(orderedSpaces[index].spaceId) },
            onDropped = { reorderedIds ->
                pendingOrder = reorderedIds
                onReorderSpaces(reorderedIds)
            }
        )
    ) {
        reorder.displayedOrder(orderedSpaces).forEachIndexed { index, space ->
            key(space.spaceId) {
                SpaceRow(
                    displayName = shownSpaceName(space.displayName),
                    isActive = space.spaceId == activeSpaceId,
                    isBeingMoved = space.spaceId == reorder.draggedKey,
                    modifier = Modifier
                        .reorderRowMotion(index, space.spaceId, reorder)
                        .mobileMenuDragOption { onOpenSpace(space.spaceId) }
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
private fun SpaceMenuIcon(icon: Painter, tint: Color) {
    Icon(
        painter = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(20.dp)
    )
}
