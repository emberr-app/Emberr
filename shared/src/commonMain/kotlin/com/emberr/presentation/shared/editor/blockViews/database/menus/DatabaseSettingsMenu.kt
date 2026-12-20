// The database Settings menu: options for the active view and for the whole database.
package com.emberr.presentation.shared.editor.blockViews.database.menus

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import com.emberr.domain.database.activeView
import com.emberr.domain.database.calendarDateColumn
import com.emberr.domain.database.calendarDateValueTypes
import com.emberr.domain.database.calculationsFor
import com.emberr.domain.database.columnWithKey
import com.emberr.domain.database.groupByColumn
import com.emberr.domain.database.listGroupColumn
import com.emberr.domain.database.shownCardPreview
import com.emberr.domain.database.valueTypesThatCanGroupRows
import com.emberr.domain.database.withTextWrapInEveryColumn
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseCardPreview
import com.emberr.domain.model.DatabaseCardSize
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseDateGrouping
import com.emberr.domain.model.DatabaseLoadLimitChoices
import com.emberr.domain.model.DatabaseView
import com.emberr.domain.model.DatabaseViewType
import com.emberr.domain.model.PropertyValueType
import com.emberr.domain.model.columnKey
import com.emberr.domain.model.valueTypeOf
import com.emberr.domain.table.DeviceTableLayoutStore
import com.emberr.presentation.shared.components.controls.EmberrSwitch
import com.emberr.presentation.shared.editor.blockViews.rememberDeviceTableLayout
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockEditor
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseGroupColumnChoices
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenu
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuLayer
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuMessage
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuOption
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuSectionDivider
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuSectionLabel
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseOptionIcon
import com.emberr.presentation.shared.editor.blockViews.database.displayLabelOf
import com.emberr.presentation.shared.editor.blockViews.database.displayName
import com.emberr.presentation.shared.editor.blockViews.database.shortDisplayName
import com.emberr.presentation.shared.editor.blockViews.database.iconOf
import com.emberr.presentation.shared.editor.blockViews.database.rowCountText
import com.emberr.presentation.shared.editor.blockViews.database.shownName
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.arrow_down
import emberr.shared.generated.resources.calendar_day
import emberr.shared.generated.resources.eye_closed
import emberr.shared.generated.resources.eye_open
import emberr.shared.generated.resources.ghost_smile
import emberr.shared.generated.resources.hash
import emberr.shared.generated.resources.image
import emberr.shared.generated.resources.kanban
import emberr.shared.generated.resources.lock
import emberr.shared.generated.resources.maximize_2
import emberr.shared.generated.resources.pin_tack
import emberr.shared.generated.resources.sigma
import emberr.shared.generated.resources.textalign_justifycenter2
import emberr.shared.generated.resources.trash
import org.jetbrains.compose.resources.DrawableResource
import org.koin.compose.koinInject
import emberr.shared.generated.resources.database_all_views
import emberr.shared.generated.resources.database_card_preview
import emberr.shared.generated.resources.database_card_size
import emberr.shared.generated.resources.database_count_only
import emberr.shared.generated.resources.database_delete_database
import emberr.shared.generated.resources.database_freeze_title_column
import emberr.shared.generated.resources.database_calendar_date_property
import emberr.shared.generated.resources.database_group_by
import emberr.shared.generated.resources.database_group_by_none
import emberr.shared.generated.resources.database_group_calculation
import emberr.shared.generated.resources.database_group_dates_by
import emberr.shared.generated.resources.database_hidden_column_count
import emberr.shared.generated.resources.database_hide_empty_groups
import emberr.shared.generated.resources.database_load_limit
import emberr.shared.generated.resources.database_lock_database
import emberr.shared.generated.resources.database_named_view
import emberr.shared.generated.resources.database_no_columns_to_show_or_hide
import emberr.shared.generated.resources.database_row_count_setting
import emberr.shared.generated.resources.database_settings_title
import emberr.shared.generated.resources.database_show_hide_columns
import emberr.shared.generated.resources.database_wrap_cell_text
import emberr.shared.generated.resources.editor_show_icon
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Shows the Settings menu: the active view's options first, then the options for the whole database. */
@Composable
internal fun DatabaseSettingsMenu(
    expanded: Boolean,
    block: DatabaseBlock,
    editor: DatabaseBlockEditor,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val activeView = block.activeView()
    val hiddenColumnCount = block.columns.count { it.columnKey in activeView.hiddenColumnKeys }
    val tableLayoutStore = koinInject<DeviceTableLayoutStore>()
    val freezesTitleColumn = rememberDeviceTableLayout(block.id).freezesTitleColumn(activeView)
    val showsCards = activeView.type == DatabaseViewType.GALLERY || activeView.type == DatabaseViewType.BOARD
    val placesRowsByDate = activeView.type == DatabaseViewType.CALENDAR || activeView.type == DatabaseViewType.TIMELINE

    DatabaseMenu(expanded = expanded, title = stringResource(Res.string.database_settings_title), onDismiss = onDismiss) { closeAnd ->
        DatabaseMenuSectionLabel(text = stringResource(Res.string.database_named_view, activeView.shownName()))
        DatabaseMenuOption(
            label = stringResource(Res.string.editor_show_icon),
            icon = { DatabaseOptionIcon(Res.drawable.ghost_smile) },
            trailing = { EmberrSwitch(isOn = activeView.showsIcon) },
            onClick = { editor.setViewShowsIcon(block.id, activeView.id, !activeView.showsIcon) }
        )
        if (activeView.type == DatabaseViewType.TABLE) {
            DatabaseMenuOption(
                label = stringResource(Res.string.database_freeze_title_column),
                icon = { DatabaseOptionIcon(Res.drawable.pin_tack) },
                trailing = { EmberrSwitch(isOn = freezesTitleColumn) },
                onClick = { tableLayoutStore.setFreezesTitleColumn(block.id, activeView.id, !freezesTitleColumn) }
            )
            DatabaseMenuOption(
                label = stringResource(Res.string.database_wrap_cell_text),
                icon = { DatabaseOptionIcon(Res.drawable.textalign_justifycenter2) },
                trailing = { EmberrSwitch(isOn = activeView.wrapsCellText) },
                onClick = { editor.changeView(block.id, activeView.id) { it.withTextWrapInEveryColumn(!it.wrapsCellText) } }
            )
        }
        if (showsCards) {
            DatabaseCardPreviewOption(block = block, view = activeView, editor = editor)
        }
        if (activeView.type == DatabaseViewType.BOARD) {
            DatabaseBoardGroupingOptions(block = block, view = activeView, editor = editor)
        }
        if (activeView.type == DatabaseViewType.LIST) {
            DatabaseListGroupingOptions(block = block, view = activeView, editor = editor)
        }
        if (placesRowsByDate) {
            DatabaseDatePropertyOption(block = block, view = activeView, editor = editor)
        }
        if (showsCards) {
            DatabaseMenuLayer(
                title = stringResource(Res.string.database_card_size),
                anchor = { openLayer ->
                    DatabaseMenuOption(
                        label = stringResource(Res.string.database_card_size),
                        icon = { DatabaseOptionIcon(Res.drawable.maximize_2) },
                        trailing = {
                            Text(
                                text = activeView.cardSize.displayName(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline,
                                maxLines = 1
                            )
                        },
                        onClick = openLayer
                    )
                }
            ) { closeLayerAnd ->
                DatabaseCardSize.entries.forEach { cardSize ->
                    DatabaseMenuOption(
                        label = cardSize.displayName(),
                        isSelected = cardSize == activeView.cardSize,
                        onClick = { closeLayerAnd { editor.setViewCardSize(block.id, activeView.id, cardSize) } }
                    )
                }
            }
        }

        if (!placesRowsByDate) {
            DatabaseLoadLimitAndColumnOptions(block = block, view = activeView, editor = editor, hiddenColumnCount = hiddenColumnCount)
        }

        DatabaseMenuSectionDivider()
        DatabaseMenuSectionLabel(text = stringResource(Res.string.database_all_views))
        DatabaseMenuOption(
            label = stringResource(Res.string.database_row_count_setting),
            icon = { DatabaseOptionIcon(Res.drawable.hash) },
            trailing = { EmberrSwitch(isOn = block.showsRowCount) },
            onClick = { editor.setShowsRowCount(block.id, !block.showsRowCount) }
        )
        DatabaseColorRulesOption(block = block, editor = editor)
        DatabaseMenuOption(
            label = stringResource(Res.string.database_lock_database),
            icon = { DatabaseOptionIcon(Res.drawable.lock) },
            trailing = { EmberrSwitch(isOn = block.isLocked) },
            onClick = { closeAnd { editor.setLocked(block.id, true) } }
        )
        DatabaseMenuOption(
            label = stringResource(Res.string.database_delete_database),
            icon = { DatabaseOptionIcon(Res.drawable.trash, tint = MaterialTheme.colorScheme.error) },
            labelColor = MaterialTheme.colorScheme.error,
            onClick = { closeAnd(onDelete) }
        )
    }
}

/** Shows the Card preview option, which opens a list to pick the first image, the cover image or no picture. */
@Composable
private fun DatabaseCardPreviewOption(block: DatabaseBlock, view: DatabaseView, editor: DatabaseBlockEditor) {
    val shownPreview = view.shownCardPreview()
    DatabaseMenuLayer(
        title = stringResource(Res.string.database_card_preview),
        anchor = { openLayer ->
            DatabaseMenuOption(
                label = stringResource(Res.string.database_card_preview),
                icon = { DatabaseOptionIcon(Res.drawable.image) },
                trailing = {
                    Text(
                        text = shownPreview.displayName(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                        maxLines = 1
                    )
                },
                onClick = openLayer
            )
        }
    ) { closeLayerAnd ->
        DatabaseCardPreview.entries.forEach { preview ->
            DatabaseMenuOption(
                label = preview.displayName(),
                isSelected = preview == shownPreview,
                onClick = { closeLayerAnd { editor.setViewCardPreview(block.id, view.id, preview) } }
            )
        }
    }
}

/** Shows how many rows the view loads at first and which columns it shows. */
@Composable
private fun DatabaseLoadLimitAndColumnOptions(block: DatabaseBlock, view: DatabaseView, editor: DatabaseBlockEditor, hiddenColumnCount: Int) {
    DatabaseMenuLayer(
        title = stringResource(Res.string.database_load_limit),
        anchor = { openLayer ->
            DatabaseMenuOption(
                label = stringResource(Res.string.database_load_limit),
                icon = { DatabaseOptionIcon(Res.drawable.arrow_down) },
                trailing = { DatabaseSettingValueText(text = rowCountText(view.loadLimit)) },
                onClick = openLayer
            )
        }
    ) { closeLayerAnd ->
        DatabaseLoadLimitChoices.forEach { loadLimit ->
            DatabaseMenuOption(
                label = rowCountText(loadLimit),
                isSelected = loadLimit == view.loadLimit,
                onClick = { closeLayerAnd { editor.changeView(block.id, view.id) { it.copy(loadLimit = loadLimit) } } }
            )
        }
    }

    DatabaseMenuLayer(
        title = stringResource(Res.string.database_show_hide_columns),
        anchor = { openLayer ->
            DatabaseMenuOption(
                label = stringResource(Res.string.database_show_hide_columns),
                icon = { DatabaseOptionIcon(Res.drawable.eye_open) },
                trailing = if (hiddenColumnCount == 0) null else {
                    {
                        Text(
                            text = pluralStringResource(Res.plurals.database_hidden_column_count, hiddenColumnCount, hiddenColumnCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                            maxLines = 1
                        )
                    }
                },
                onClick = openLayer
            )
        }
    ) { _ ->
        if (block.columns.isEmpty()) {
            DatabaseMenuMessage(text = stringResource(Res.string.database_no_columns_to_show_or_hide), color = MaterialTheme.colorScheme.outline)
        }
        block.columns.forEach { column ->
            key(column.columnKey) {
                val isShown = column.columnKey !in view.hiddenColumnKeys
                DatabaseMenuOption(
                    label = block.displayLabelOf(column),
                    icon = { DatabaseOptionIcon(block.iconOf(column)) },
                    trailing = { EmberrSwitch(isOn = isShown) },
                    onClick = { editor.setColumnShown(block.id, view.id, column, !isShown) }
                )
            }
        }
    }
}

/** Shows the Board view's Group by picker and the options for its groups. */
@Composable
private fun DatabaseBoardGroupingOptions(block: DatabaseBlock, view: DatabaseView, editor: DatabaseBlockEditor) {
    val groupColumn = block.groupByColumn(view)
    DatabaseGroupColumnPicker(
        block = block,
        view = view,
        editor = editor,
        title = stringResource(Res.string.database_group_by),
        icon = Res.drawable.kanban,
        chosenColumn = groupColumn,
        allowedValueTypes = valueTypesThatCanGroupRows,
        offersNoGrouping = false
    )
    DatabaseGroupDisplayOptions(block = block, view = view, editor = editor, groupColumn = groupColumn, offersHidingEmptyGroups = true)
}

/** Shows the List view's Group by picker, with None first, and the group options once the list is grouped. */
@Composable
private fun DatabaseListGroupingOptions(block: DatabaseBlock, view: DatabaseView, editor: DatabaseBlockEditor) {
    val groupColumn = block.listGroupColumn(view)
    DatabaseGroupColumnPicker(
        block = block,
        view = view,
        editor = editor,
        title = stringResource(Res.string.database_group_by),
        icon = Res.drawable.kanban,
        chosenColumn = groupColumn,
        allowedValueTypes = valueTypesThatCanGroupRows,
        offersNoGrouping = true
    )
    if (groupColumn != null) {
        DatabaseGroupDisplayOptions(block = block, view = view, editor = editor, groupColumn = groupColumn, offersHidingEmptyGroups = false)
    }
}

/** Shows the Calendar and Timeline views' picker for the date property that places rows on days. */
@Composable
private fun DatabaseDatePropertyOption(block: DatabaseBlock, view: DatabaseView, editor: DatabaseBlockEditor) {
    DatabaseGroupColumnPicker(
        block = block,
        view = view,
        editor = editor,
        title = stringResource(Res.string.database_calendar_date_property),
        icon = Res.drawable.calendar_day,
        chosenColumn = block.calendarDateColumn(view),
        allowedValueTypes = calendarDateValueTypes,
        offersNoGrouping = false
    )
}

/** Shows a menu row that opens the list of columns of [allowedValueTypes] the view can group by, or add as a new property. */
@Composable
private fun DatabaseGroupColumnPicker(
    block: DatabaseBlock,
    view: DatabaseView,
    editor: DatabaseBlockEditor,
    title: String,
    icon: DrawableResource,
    chosenColumn: DatabaseColumnTarget?,
    allowedValueTypes: List<PropertyValueType>,
    offersNoGrouping: Boolean
) {
    val noGroupingLabel = stringResource(Res.string.database_group_by_none)
    val chosenText = when {
        chosenColumn != null -> block.displayLabelOf(chosenColumn)
        offersNoGrouping -> noGroupingLabel
        else -> null
    }

    DatabaseMenuLayer(
        title = title,
        anchor = { openLayer ->
            DatabaseMenuOption(
                label = title,
                icon = { DatabaseOptionIcon(icon) },
                trailing = if (chosenText == null) null else { { DatabaseSettingValueText(text = chosenText) } },
                onClick = openLayer
            )
        }
    ) { closeLayerAnd ->
        DatabaseGroupColumnChoices(
            block = block,
            view = view,
            editor = editor,
            chosenColumn = chosenColumn,
            allowedValueTypes = allowedValueTypes,
            offersNoGrouping = offersNoGrouping,
            closeAnd = closeLayerAnd
        )
    }
}

/** Shows how a grouped view's groups look: date grouping, hiding empty groups when offered, and the group calculation. */
@Composable
private fun DatabaseGroupDisplayOptions(
    block: DatabaseBlock,
    view: DatabaseView,
    editor: DatabaseBlockEditor,
    groupColumn: DatabaseColumnTarget?,
    offersHidingEmptyGroups: Boolean
) {
    val groupValueType = if (groupColumn == null) null else block.valueTypeOf(groupColumn)

    if (groupValueType?.holdsDate == true) {
        DatabaseMenuLayer(
            title = stringResource(Res.string.database_group_dates_by),
            anchor = { openLayer ->
                DatabaseMenuOption(
                    label = stringResource(Res.string.database_group_dates_by),
                    icon = { DatabaseOptionIcon(Res.drawable.calendar_day) },
                    trailing = { DatabaseSettingValueText(text = view.dateGrouping.displayName()) },
                    onClick = openLayer
                )
            }
        ) { closeLayerAnd ->
            DatabaseDateGrouping.entries.forEach { dateGrouping ->
                DatabaseMenuOption(
                    label = dateGrouping.displayName(),
                    isSelected = dateGrouping == view.dateGrouping,
                    onClick = {
                        closeLayerAnd {
                            editor.changeView(block.id, view.id) {
                                it.copy(dateGrouping = dateGrouping, hiddenGroupKeys = emptyList(), collapsedGroupKeys = emptyList())
                            }
                        }
                    }
                )
            }
        }
    }

    if (offersHidingEmptyGroups) {
        DatabaseMenuOption(
            label = stringResource(Res.string.database_hide_empty_groups),
            icon = { DatabaseOptionIcon(Res.drawable.eye_closed) },
            trailing = { EmberrSwitch(isOn = view.hidesEmptyGroups) },
            onClick = { editor.changeView(block.id, view.id) { it.copy(hidesEmptyGroups = !it.hidesEmptyGroups) } }
        )
    }

    DatabaseGroupCalculationOption(block = block, view = view, editor = editor)
}

/** Shows the Group calculation row, with its calculation and column on the right, and opens its picker. */
@Composable
private fun DatabaseGroupCalculationOption(block: DatabaseBlock, view: DatabaseView, editor: DatabaseBlockEditor) {
    val calculationColumn = block.columnWithKey(view.groupCalculationColumnKey)
    val calculation = view.groupCalculation
    val columnsToCalculate = listOf<DatabaseColumnTarget>(DatabaseColumnTarget.NotesTitle) + block.columns

    DatabaseMenuLayer(
        title = stringResource(Res.string.database_group_calculation),
        anchor = { openLayer ->
            DatabaseMenuOption(
                label = stringResource(Res.string.database_group_calculation),
                icon = { DatabaseOptionIcon(Res.drawable.sigma) },
                trailing = if (calculationColumn == null || calculation == null) null else {
                    { DatabaseSettingValueText(text = "${calculation.shortDisplayName()} · ${block.displayLabelOf(calculationColumn)}") }
                },
                onClick = openLayer
            )
        }
    ) { closeCalculationAnd ->
        DatabaseMenuOption(
            label = stringResource(Res.string.database_count_only),
            isSelected = calculation == null,
            onClick = {
                closeCalculationAnd {
                    editor.changeView(block.id, view.id) { it.copy(groupCalculationColumnKey = null, groupCalculation = null) }
                }
            }
        )
        columnsToCalculate.forEach { column ->
            key(column.columnKey) {
                val valueType = block.valueTypeOf(column) ?: PropertyValueType.TEXT
                DatabaseMenuLayer(
                    title = block.displayLabelOf(column),
                    anchor = { openColumn ->
                        DatabaseMenuOption(
                            label = block.displayLabelOf(column),
                            icon = { DatabaseOptionIcon(block.iconOf(column)) },
                            isSelected = column == calculationColumn && calculation != null,
                            onClick = openColumn
                        )
                    }
                ) { closeColumnAnd ->
                    calculationsFor(valueType).forEach { option ->
                        DatabaseMenuOption(
                            label = option.displayName(),
                            isSelected = column == calculationColumn && option == calculation,
                            onClick = {
                                closeColumnAnd {
                                    closeCalculationAnd {
                                        editor.changeView(block.id, view.id) {
                                            it.copy(groupCalculationColumnKey = column.columnKey, groupCalculation = option)
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

/** Shows a setting's current value in small grey text at the end of its row. */
@Composable
private fun DatabaseSettingValueText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.outline,
        maxLines = 1
    )
}
