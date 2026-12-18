// The database Filter menu: the active view's filters, each in its own editor, and the option to add one.
package com.emberr.presentation.shared.editor.blockViews.database.menus

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emberr.domain.database.activeView
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.presentation.shared.components.visuals.orHighContrastLine
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockEditor
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseFilterEditor
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenu
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuLayer
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuOption
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuRowInset
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuSectionDivider
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuSectionLabel
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseOptionIcon
import com.emberr.presentation.shared.editor.blockViews.database.displayLabelOf
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.database_add_filter
import emberr.shared.generated.resources.database_filter
import emberr.shared.generated.resources.database_filter_by
import org.jetbrains.compose.resources.stringResource

private val FilterDividerVerticalPadding = 8.dp
private const val FilterDividerAlpha = 0.15f

/** Shows the Filter menu: a column list to start the first filter, or the active view's filters with Add filter. */
@Composable
internal fun DatabaseFilterMenu(
    expanded: Boolean,
    block: DatabaseBlock,
    editor: DatabaseBlockEditor,
    onDismiss: () -> Unit
) {
    val view = block.activeView()
    val columnTargets = listOf<DatabaseColumnTarget>(DatabaseColumnTarget.NotesTitle) + block.columns

    DatabaseMenu(expanded = expanded, title = stringResource(Res.string.database_filter), onDismiss = onDismiss) { _ ->
        if (view.filters.isEmpty()) {
            DatabaseMenuSectionLabel(text = stringResource(Res.string.database_filter_by))
            DatabaseColumnChoices(
                block = block,
                columns = columnTargets,
                selectedColumn = null,
                onPick = { target -> editor.addFilter(block.id, view.id, target) }
            )
        } else {
            view.filters.forEachIndexed { index, filter ->
                key(filter.id) {
                    if (index > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = DatabaseMenuRowInset, vertical = FilterDividerVerticalPadding),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = FilterDividerAlpha).orHighContrastLine()
                        )
                    }
                    DatabaseMenuSectionLabel(text = block.displayLabelOf(filter.target))
                    DatabaseFilterEditor(
                        block = block,
                        filter = filter,
                        editor = editor,
                        onChange = { change -> editor.changeFilter(block.id, view.id, filter.id, change) },
                        onRemove = { editor.removeFilter(block.id, view.id, filter.id) }
                    )
                }
            }

            DatabaseMenuSectionDivider()
            DatabaseMenuLayer(
                title = stringResource(Res.string.database_add_filter),
                anchor = { openLayer ->
                    DatabaseMenuOption(
                        label = stringResource(Res.string.database_add_filter),
                        icon = { DatabaseOptionIcon(Res.drawable.plus) },
                        onClick = openLayer
                    )
                }
            ) { closeLayerAnd ->
                DatabaseColumnChoices(
                    block = block,
                    columns = columnTargets,
                    selectedColumn = null,
                    onPick = { target -> closeLayerAnd { editor.addFilter(block.id, view.id, target) } }
                )
            }
        }
    }
}
