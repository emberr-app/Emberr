// The list of columns a database view can be grouped by, or placed on a calendar by, with properties that can be added for it.
package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import com.emberr.domain.database.builtInPropertiesNotYetAdded
import com.emberr.domain.database.customPropertiesNotShown
import com.emberr.domain.database.groupedBy
import com.emberr.domain.database.sharedPropertiesNotYetAdded
import com.emberr.domain.database.withoutGrouping
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseView
import com.emberr.domain.model.PropertyValueType
import com.emberr.domain.model.columnKey
import com.emberr.domain.model.valueTypeOf
import com.emberr.presentation.shared.editor.blockViews.property.displayName
import com.emberr.presentation.shared.editor.blockViews.property.iconResource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.database_add_a_property
import emberr.shared.generated.resources.database_group_by_none
import emberr.shared.generated.resources.database_new_property
import emberr.shared.generated.resources.plus
import org.jetbrains.compose.resources.stringResource

/** Lists the columns of [allowedValueTypes] the view can group by, ticking [chosenColumn], then the properties that can be added for it. */
@Composable
internal fun DatabaseGroupColumnChoices(
    block: DatabaseBlock,
    view: DatabaseView,
    editor: DatabaseBlockEditor,
    chosenColumn: DatabaseColumnTarget?,
    allowedValueTypes: List<PropertyValueType>,
    offersNoGrouping: Boolean,
    closeAnd: (() -> Unit) -> Unit
) {
    val noGroupingLabel = stringResource(Res.string.database_group_by_none)
    val allowedColumns = block.columns.filter { column ->
        val valueType = block.valueTypeOf(column)
        valueType != null && valueType in allowedValueTypes
    }

    if (offersNoGrouping) {
        DatabaseMenuOption(
            label = noGroupingLabel,
            isSelected = chosenColumn == null,
            onClick = { closeAnd { editor.changeView(block.id, view.id) { it.withoutGrouping() } } }
        )
    }
    allowedColumns.forEach { column ->
        key(column.columnKey) {
            DatabaseMenuOption(
                label = block.displayLabelOf(column),
                icon = { DatabaseOptionIcon(block.iconOf(column)) },
                isSelected = column == chosenColumn,
                onClick = { closeAnd { editor.changeView(block.id, view.id) { it.groupedBy(column.columnKey) } } }
            )
        }
    }

    val builtInPropertiesToAdd = block.builtInPropertiesNotYetAdded().filter { it.valueType in allowedValueTypes }
    val customPropertiesToShow = block.customPropertiesNotShown().filter { it.valueType in allowedValueTypes }
    val sharedPropertiesToAdd = block.sharedPropertiesNotYetAdded(rememberSharedProperties()).filter { it.valueType in allowedValueTypes }
    if (builtInPropertiesToAdd.isNotEmpty() || customPropertiesToShow.isNotEmpty() || sharedPropertiesToAdd.isNotEmpty()) {
        if (allowedColumns.isNotEmpty() || offersNoGrouping) {
            DatabaseMenuSectionDivider()
        }
        DatabaseMenuSectionLabel(text = stringResource(Res.string.database_add_a_property))
    }
    builtInPropertiesToAdd.forEach { propertyType ->
        DatabaseMenuOption(
            label = propertyType.displayName(),
            icon = { DatabaseOptionIcon(propertyType.iconResource()) },
            onClick = {
                closeAnd { editor.addColumn(block.id, DatabaseColumnTarget.Property(propertyType), viewIdToGroupByIt = view.id) }
            }
        )
    }
    customPropertiesToShow.forEach { property ->
        key(property.id) {
            DatabaseMenuOption(
                label = property.name,
                icon = { DatabaseOptionIcon(property.valueType.iconResource()) },
                onClick = {
                    closeAnd { editor.addColumn(block.id, DatabaseColumnTarget.CustomProperty(property.id), viewIdToGroupByIt = view.id) }
                }
            )
        }
    }
    sharedPropertiesToAdd.forEach { property ->
        key(property.id) {
            DatabaseMenuOption(
                label = property.name,
                icon = { DatabaseOptionIcon(property.valueType.iconResource()) },
                onClick = { closeAnd { editor.addSharedProperty(block.id, property, viewIdToGroupByIt = view.id) } }
            )
        }
    }

    DatabaseMenuLayer(
        title = stringResource(Res.string.database_new_property),
        showsCloseButton = false,
        anchor = { openNewProperty ->
            DatabaseMenuOption(
                label = stringResource(Res.string.database_new_property),
                icon = { DatabaseOptionIcon(Res.drawable.plus) },
                onClick = openNewProperty
            )
        }
    ) { closeNewPropertyAnd ->
        DatabaseNewPropertyPage(
            block = block,
            editor = editor,
            onCancel = { closeNewPropertyAnd { } },
            closeAnd = { action -> closeNewPropertyAnd { closeAnd(action) } },
            allowedValueTypes = allowedValueTypes,
            viewIdToGroupByIt = view.id
        )
    }
}
