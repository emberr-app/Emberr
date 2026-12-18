// The database Sort menu: the active view's sorts and their directions, and the column list that Sort and Filter pick from.
package com.emberr.presentation.shared.editor.blockViews.database.menus

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.buttons.MenuChoiceButton
import com.emberr.domain.database.activeView
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseSort
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockEditor
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenu
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuLayer
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuOption
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuRowInset
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuSectionDivider
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuSectionLabel
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseOptionIcon
import com.emberr.presentation.shared.editor.blockViews.database.displayLabelOf
import com.emberr.presentation.shared.editor.blockViews.database.iconOf
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.arrow_down
import emberr.shared.generated.resources.arrow_up
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.x
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.database_add_sort
import emberr.shared.generated.resources.database_remove_all_sorts
import emberr.shared.generated.resources.database_remove_sort
import emberr.shared.generated.resources.database_sort
import emberr.shared.generated.resources.database_sort_ascending
import emberr.shared.generated.resources.database_sort_by
import emberr.shared.generated.resources.database_sort_descending
import emberr.shared.generated.resources.database_sort_order
import org.jetbrains.compose.resources.stringResource

private val SortEditorVerticalPadding = 6.dp
private val SortPickerGap = 8.dp
private const val RemoveIconAlpha = 0.6f
private val RemoveIconPadding = 4.dp
private val RemoveIconSize = 14.dp

/** Shows the Sort menu: a column list to start the first sort, or the active view's sorts with ways to add and clear them. */
@Composable
internal fun DatabaseSortMenu(
    expanded: Boolean,
    block: DatabaseBlock,
    editor: DatabaseBlockEditor,
    onDismiss: () -> Unit
) {
    val view = block.activeView()
    val sorts = view.sorts
    val columnTargets = listOf<DatabaseColumnTarget>(DatabaseColumnTarget.NotesTitle) + block.columns
    val unsortedColumns = columnTargets.filter { target -> sorts.none { it.target == target } }

    /** Saves [newSorts] as the active view's sorts. */
    fun setSorts(newSorts: List<DatabaseSort>) = editor.setSorts(block.id, view.id, newSorts)

    DatabaseMenu(expanded = expanded, title = stringResource(Res.string.database_sort), onDismiss = onDismiss) { _ ->
        if (sorts.isEmpty()) {
            DatabaseMenuSectionLabel(text = stringResource(Res.string.database_sort_by))
            DatabaseColumnChoices(
                block = block,
                columns = columnTargets,
                selectedColumn = null,
                onPick = { target -> setSorts(listOf(DatabaseSort(target = target))) }
            )
        } else {
            DatabaseActiveSorts(
                block = block,
                sorts = sorts,
                columnTargets = columnTargets,
                unsortedColumns = unsortedColumns,
                setSorts = ::setSorts
            )
        }
    }
}

/** Lists the view's sorts, each editable and removable, then Add sort and Remove all sorts. */
@Composable
private fun DatabaseActiveSorts(
    block: DatabaseBlock,
    sorts: List<DatabaseSort>,
    columnTargets: List<DatabaseColumnTarget>,
    unsortedColumns: List<DatabaseColumnTarget>,
    setSorts: (List<DatabaseSort>) -> Unit
) {
    sorts.forEachIndexed { position, sort ->
        DatabaseSortEditor(
            block = block,
            sort = sort,
            columnsToPick = columnTargets.filter { it == sort.target || it in unsortedColumns },
            onChange = { changedSort -> setSorts(sorts.toMutableList().apply { set(position, changedSort) }) },
            onRemove = { setSorts(sorts - sort) }
        )
    }

    DatabaseMenuSectionDivider()
    if (unsortedColumns.isNotEmpty()) {
        DatabaseMenuLayer(
            title = stringResource(Res.string.database_add_sort),
            anchor = { openLayer ->
                DatabaseMenuOption(
                    label = stringResource(Res.string.database_add_sort),
                    icon = { DatabaseOptionIcon(Res.drawable.plus) },
                    onClick = openLayer
                )
            }
        ) { closeLayerAnd ->
            DatabaseColumnChoices(
                block = block,
                columns = unsortedColumns,
                selectedColumn = null,
                onPick = { target -> closeLayerAnd { setSorts(sorts + DatabaseSort(target = target)) } }
            )
        }
    }
    DatabaseMenuOption(
        label = stringResource(Res.string.database_remove_all_sorts),
        icon = { DatabaseOptionIcon(Res.drawable.x, tint = MaterialTheme.colorScheme.error) },
        labelColor = MaterialTheme.colorScheme.error,
        onClick = { setSorts(emptyList()) }
    )
}

/** Shows one sort: its column picker, its direction picker and a remove button. */
@Composable
private fun DatabaseSortEditor(
    block: DatabaseBlock,
    sort: DatabaseSort,
    columnsToPick: List<DatabaseColumnTarget>,
    onChange: (DatabaseSort) -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = DatabaseMenuRowInset, vertical = SortEditorVerticalPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DatabaseMenuLayer(
            title = stringResource(Res.string.database_sort_by),
            anchor = { openLayer -> MenuChoiceButton(text = block.displayLabelOf(sort.target), onClick = openLayer) },
            anchorIsMenuRow = false
        ) { closeLayerAnd ->
            DatabaseColumnChoices(
                block = block,
                columns = columnsToPick,
                selectedColumn = sort.target,
                onPick = { target -> closeLayerAnd { onChange(sort.copy(target = target)) } }
            )
        }
        Spacer(modifier = Modifier.width(SortPickerGap))
        DatabaseMenuLayer(
            title = stringResource(Res.string.database_sort_order),
            anchor = { openLayer ->
                MenuChoiceButton(
                    text = stringResource(if (sort.isDescending) Res.string.database_sort_descending else Res.string.database_sort_ascending),
                    onClick = openLayer
                )
            },
            anchorIsMenuRow = false
        ) { closeLayerAnd ->
            DatabaseMenuOption(
                label = stringResource(Res.string.database_sort_ascending),
                isSelected = !sort.isDescending,
                icon = { DatabaseOptionIcon(Res.drawable.arrow_up) },
                onClick = { closeLayerAnd { onChange(sort.copy(isDescending = false)) } }
            )
            DatabaseMenuOption(
                label = stringResource(Res.string.database_sort_descending),
                isSelected = sort.isDescending,
                icon = { DatabaseOptionIcon(Res.drawable.arrow_down) },
                onClick = { closeLayerAnd { onChange(sort.copy(isDescending = true)) } }
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        IconTooltip(text = stringResource(Res.string.database_remove_sort)) {
            Icon(
                painter = painterResource(Res.drawable.x),
                contentDescription = stringResource(Res.string.database_remove_sort),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = RemoveIconAlpha),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onRemove)
                    .padding(RemoveIconPadding)
                    .size(RemoveIconSize)
            )
        }
    }
}

/** Lists [columns] with their icons, ticking [selectedColumn] when one is given. */
@Composable
internal fun DatabaseColumnChoices(
    block: DatabaseBlock,
    columns: List<DatabaseColumnTarget>,
    selectedColumn: DatabaseColumnTarget?,
    onPick: (DatabaseColumnTarget) -> Unit
) {
    columns.forEach { target ->
        DatabaseMenuOption(
            label = block.displayLabelOf(target),
            isSelected = if (selectedColumn == null) null else target == selectedColumn,
            icon = { DatabaseOptionIcon(block.iconOf(target)) },
            onClick = { onPick(target) }
        )
    }
}
