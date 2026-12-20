// Sizes and helpers shared by the database Table view: the selection column and frozen cells.
package com.emberr.presentation.shared.editor.blockViews.database.table

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseSidePadding

internal val DatabaseSelectionColumnWidth = 40.dp
private const val FrozenCellZIndex = 2f

/** Keeps a frozen cell at the left edge while the table scrolls sideways, painted over the cells passing under it. */
internal fun Modifier.staysInPlaceWhileScrolling(
    isFrozen: Boolean,
    scrollState: ScrollState,
    background: Color
): Modifier =
    if (!isFrozen) {
        this
    } else {
        this
            .zIndex(FrozenCellZIndex)
            .graphicsLayer { translationX = (scrollState.value - DatabaseSidePadding.toPx()).coerceAtLeast(0f) }
            .background(background)
    }
