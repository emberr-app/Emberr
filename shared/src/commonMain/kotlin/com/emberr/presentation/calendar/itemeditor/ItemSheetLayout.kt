// The frame that the editing and read-only sides of the event and to-do sheet share: title, line, content and buttons.
package com.emberr.presentation.calendar.itemeditor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.buttons.PlainIconButton
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_delete_event
import emberr.shared.generated.resources.calendar_delete_task
import emberr.shared.generated.resources.common_delete
import emberr.shared.generated.resources.trash
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val EditorSpacing = 14.dp
private val EditorTopPadding = 36.dp
private val TitleDividerPadding = 4.dp
private val BottomButtonGap = 12.dp
private val DeleteIconEdgeOffset = 11.dp
private const val TITLE_SCALE = 1.15f

/** The item's title, larger and heavier than the times below it so it reads as the main heading. */
internal val ItemTitleStyle: TextStyle
    @Composable get() {
        val titleLarge = MaterialTheme.typography.titleLarge
        return titleLarge.copy(
            fontSize = titleLarge.fontSize * TITLE_SCALE,
            lineHeight = titleLarge.lineHeight * TITLE_SCALE,
            fontWeight = FontWeight.Medium
        )
    }

/** Lays out the sheet: the title with its delete button, a line, the content, and the buttons at the bottom. */
@Composable
internal fun ItemSheetLayout(
    isTask: Boolean,
    onDelete: (() -> Unit)?,
    title: @Composable RowScope.() -> Unit,
    buttons: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = EditorTopPadding),
        verticalArrangement = Arrangement.spacedBy(EditorSpacing)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RowIconGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            title()
            if (onDelete != null) DeleteItemButton(isTask = isTask, onDelete = onDelete)
        }
        ItemDivider(modifier = Modifier.padding(vertical = TitleDividerPadding))
        Column(verticalArrangement = Arrangement.spacedBy(TimeSectionGap), content = content)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BottomButtonGap),
            content = buttons
        )
    }
}

/** The red trash button for deleting an event or task, lined up with the title's first line and the right edge of the tiles. */
@Composable
private fun DeleteItemButton(isTask: Boolean, onDelete: () -> Unit) {
    val lineHeight = with(LocalDensity.current) { ItemTitleStyle.lineHeight.toDp() }
    Box(modifier = Modifier.offset(x = DeleteIconEdgeOffset).height(lineHeight).wrapContentHeight(unbounded = true)) {
        PlainIconButton(
            icon = painterResource(Res.drawable.trash),
            contentDescription = stringResource(Res.string.common_delete),
            tint = MaterialTheme.colorScheme.error,
            tooltip = stringResource(if (isTask) Res.string.calendar_delete_task else Res.string.calendar_delete_event),
            onClick = onDelete
        )
    }
}
