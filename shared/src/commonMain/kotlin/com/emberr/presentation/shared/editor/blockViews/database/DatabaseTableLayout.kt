package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import com.emberr.presentation.shared.components.visuals.drawEdgesInside
import com.emberr.presentation.shared.components.visuals.wholePixelLineWidth
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.domain.util.system.isDesktopPlatform

internal val DatabaseSelectionColumnWidth = 40.dp
internal val DatabaseTableBorderWidth = 0.8.dp
internal val DatabaseInlineIconSize = if (isDesktopPlatform) 18.dp else 16.dp
private const val DesktopInlineIconAlpha = 0.6f

@Composable
internal fun databaseInlineIconTint(mobileTint: Color): Color =
    if (isDesktopPlatform) MaterialTheme.colorScheme.onSurface.copy(alpha = DesktopInlineIconAlpha) else mobileTint
private const val FrozenCellZIndex = 2f

internal fun Modifier.staysInPlaceWhileScrolling(
    isFrozen: Boolean,
    scrollState: ScrollState,
    background: Color,
    leftBorderColor: Color? = null
): Modifier =
    if (!isFrozen) {
        this
    } else {
        this
            .zIndex(FrozenCellZIndex)
            .graphicsLayer { translationX = (scrollState.value - DatabaseSidePadding.toPx()).coerceAtLeast(0f) }
            .background(background)
            .then(if (leftBorderColor == null) Modifier else Modifier.leftBorderOnceScrolled(scrollState, leftBorderColor))
    }

private fun Modifier.leftBorderOnceScrolled(scrollState: ScrollState, color: Color): Modifier = drawWithContent {
    drawContent()
    if (scrollState.value <= DatabaseSidePadding.toPx()) return@drawWithContent
    drawEdgesInside(color, wholePixelLineWidth(DatabaseTableBorderWidth), left = true)
}

@Stable
internal class DatabaseRowSelection {
    var selectedRowIds by mutableStateOf(emptySet<String>())
        private set

    var isSelecting by mutableStateOf(false)
        private set

    fun isSelected(rowNoteId: String): Boolean = rowNoteId in selectedRowIds

    fun select(rowNoteId: String) {
        selectedRowIds = selectedRowIds + rowNoteId
        isSelecting = true
    }

    fun toggle(rowNoteId: String) {
        selectedRowIds = if (rowNoteId in selectedRowIds) selectedRowIds - rowNoteId else selectedRowIds + rowNoteId
    }

    fun keepOnly(rowNoteIds: List<String>) {
        val stillShown = selectedRowIds.intersect(rowNoteIds.toSet())
        if (stillShown.size != selectedRowIds.size) selectedRowIds = stillShown
    }

    fun selectAll(rowNoteIds: List<String>) {
        selectedRowIds = rowNoteIds.toSet()
        isSelecting = true
    }

    fun unselectAll() {
        selectedRowIds = emptySet()
    }

    fun stopSelecting() {
        selectedRowIds = emptySet()
        isSelecting = false
    }
}
