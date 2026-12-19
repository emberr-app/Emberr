// The page for adding a new property to a database, opened from the table header and from the group-by and calendar column pickers.
package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emberr.domain.database.isPropertyNameTaken
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseCustomProperty
import com.emberr.domain.model.PropertyValueType
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.properties.PropertyEditor
import com.emberr.presentation.properties.PropertyEditorState
import com.emberr.presentation.shared.components.controls.EmberrSwitch
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheetOption
import com.emberr.presentation.shared.editor.slash.rememberCustomProperties
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.database_add_to_properties
import org.jetbrains.compose.resources.stringResource

private val NewPropertyValueTypesMaxHeight = 280.dp
private val AddToPropertiesOptionTopPadding = 8.dp

/** Shows the name and type fields for a new property, and creates it in the database on Save, or on desktop on Enter or close. */
@Composable
internal fun DatabaseNewPropertyPage(
    block: DatabaseBlock,
    editor: DatabaseBlockEditor,
    onCancel: () -> Unit,
    closeAnd: (() -> Unit) -> Unit,
    allowedValueTypes: List<PropertyValueType> = PropertyValueType.entries,
    viewIdToGroupByIt: String? = null,
    beforeColumn: DatabaseColumnTarget? = null
) {
    var state by remember {
        mutableStateOf(PropertyEditorState(propertyId = null, originalName = "", name = "", valueType = allowedValueTypes.first()))
    }
    var addsToProperties by remember { mutableStateOf(false) }
    val canAddToProperties = !state.valueType.isOnlyForDatabases
    val willAddToProperties = addsToProperties && canAddToProperties
    val sharedProperties = rememberSharedProperties()
    val isNameTaken = block.isPropertyNameTaken(state.name, ignoringPropertyId = null) ||
        (willAddToProperties && sharedProperties.any { it.name.equals(state.name.trim(), ignoreCase = true) })
    val canCreate = state.name.isNotBlank() && !isNameTaken
    var isFinished by remember { mutableStateOf(false) }
    val latestCreateOnClose by rememberUpdatedState({
        if (canCreate && !isFinished) {
            editor.createProperty(block.id, state.name, state.valueType, viewIdToGroupByIt, beforeColumn, willAddToProperties)
        }
    })

    // Adds the property when the desktop menu closes, if its name is filled in and free.
    DisposableEffect(Unit) {
        onDispose {
            if (isDesktopPlatform) latestCreateOnClose()
        }
    }

    DatabaseMenuContent {
        PropertyEditor(
            state = state,
            isNameTaken = isNameTaken,
            onNameChange = { state = state.copy(name = it) },
            onValueTypeChange = { state = state.copy(valueType = it) },
            onDeleteRequest = {},
            onDeleteCancel = {},
            onDeleteConfirm = {},
            onCancel = onCancel,
            onSave = {
                if (canCreate) {
                    isFinished = true
                    val name = state.name
                    val valueType = state.valueType
                    closeAnd { editor.createProperty(block.id, name, valueType, viewIdToGroupByIt, beforeColumn, willAddToProperties) }
                }
            },
            allowedValueTypes = allowedValueTypes,
            valueTypesMaxHeight = if (isDesktopPlatform) NewPropertyValueTypesMaxHeight else null,
            extraOptions = {
                if (canAddToProperties) {
                    DatabaseAddToPropertiesOption(isOn = addsToProperties, onToggle = { addsToProperties = !addsToProperties })
                }
            },
            showsCancelAndSave = !isDesktopPlatform
        )
    }
}

/** Shows the switch that also adds the new property to the shared Properties list. */
@Composable
private fun DatabaseAddToPropertiesOption(isOn: Boolean, onToggle: () -> Unit) {
    val label = stringResource(Res.string.database_add_to_properties)
    if (isDesktopPlatform) {
        EmberrDesktopMenuOption(
            label = label,
            onClick = onToggle,
            trailing = { EmberrSwitch(isOn = isOn) },
            modifier = Modifier.padding(top = AddToPropertiesOptionTopPadding),
            outerHorizontalPadding = 0.dp
        )
    } else {
        EmberrBottomSheetOption(
            label = label,
            onClick = onToggle,
            trailing = { EmberrSwitch(isOn = isOn) },
            modifier = Modifier.padding(top = AddToPropertiesOptionTopPadding),
            outerHorizontalPadding = 0.dp
        )
    }
}

/** Returns the properties from the shared Properties list, in the form a database column uses. */
@Composable
internal fun rememberSharedProperties(): List<DatabaseCustomProperty> {
    val customProperties = rememberCustomProperties()
    return remember(customProperties) {
        customProperties.map { DatabaseCustomProperty(id = it.propertyId, name = it.name, valueType = it.valueType) }
    }
}
