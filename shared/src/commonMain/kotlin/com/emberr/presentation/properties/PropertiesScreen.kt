// The Properties screen: the list of saved properties, with a menu or sheet to rename, retype or delete each one.
@file:OptIn(ExperimentalFoundationApi::class)

package com.emberr.presentation.properties

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.domain.model.PropertyType
import com.emberr.domain.model.PropertyValueType
import com.emberr.presentation.shared.editor.blockViews.property.displayName
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.settings.components.SettingsActionRow
import com.emberr.presentation.settings.components.SettingsDivider
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.settings.components.settingsRowSize
import com.emberr.presentation.settings.components.SettingsRowIcon
import com.emberr.presentation.settings.components.SettingsValuePill
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheetOption
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuFieldPadding
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuSaveDelay
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.shared.components.layout.EmberrTopHeaderBar
import com.emberr.presentation.shared.components.layout.PageHeaderTopPadding
import com.emberr.presentation.shared.components.layout.pageHasBackButton
import com.emberr.presentation.shared.components.layout.EmberrVerticalScrollbar
import com.emberr.presentation.shared.components.sheets.SheetBringIntoViewSpec
import com.emberr.presentation.shared.components.layout.LocalIsTitleShownInTab
import com.emberr.presentation.shared.components.layout.TopHeaderBarButtonSize
import com.emberr.presentation.shared.components.layout.topHeaderBarPadding
import com.emberr.presentation.shared.editor.blockViews.property.iconResource
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_right
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.trash
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.viewmodel.koinViewModel
import emberr.shared.generated.resources.common_back
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_delete
import emberr.shared.generated.resources.common_save
import emberr.shared.generated.resources.properties_add
import emberr.shared.generated.resources.properties_add_property
import emberr.shared.generated.resources.properties_built_in
import emberr.shared.generated.resources.properties_built_in_hint
import emberr.shared.generated.resources.properties_custom
import emberr.shared.generated.resources.properties_delete_property
import emberr.shared.generated.resources.properties_delete_question
import emberr.shared.generated.resources.properties_edit_property
import emberr.shared.generated.resources.properties_name_taken
import emberr.shared.generated.resources.properties_new_property
import emberr.shared.generated.resources.properties_property_name
import emberr.shared.generated.resources.properties_title
import emberr.shared.generated.resources.properties_value_type
import emberr.shared.generated.resources.properties_value_type_locked
import org.jetbrains.compose.resources.stringResource
import kotlinx.coroutines.delay

private val PropertiesPaneMaxWidth = 760.dp
private val DesktopTopPaddingWithoutHeader = 24.dp
private val HeaderBottomPadding = 16.dp
private val DesktopHeaderHeight = PageHeaderTopPadding + TopHeaderBarButtonSize + HeaderBottomPadding
private val PropertyEditorMenuWidth = 300.dp
private val PropertyEditorButtonsTopPadding = 12.dp
private val PropertyEditorButtonGap = 12.dp

/** What the property editor is showing: the property (null when new), its saved and typed names, its value type and whether delete is being confirmed. */
internal data class PropertyEditorState(
    val propertyId: String?,
    val originalName: String,
    val name: String,
    val valueType: PropertyValueType,
    val isConfirmingDelete: Boolean = false
)

/** The Properties screen: built-in properties to read, and custom ones to add, rename or delete in a desktop menu or phone sheet. */
@Composable
fun PropertiesScreen(
    onNavigateBack: () -> Unit = {},
    viewModel: PropertiesViewModel = koinViewModel()
) {
    val customProperties by viewModel.customProperties.collectAsState()
    var editorState by remember { mutableStateOf<PropertyEditorState?>(null) }

    val density = LocalDensity.current
    var topBarHeightPx by remember { mutableFloatStateOf(0f) }
    val showsHeader = !LocalIsTitleShownInTab.current
    val pageTopPadding = when {
        !showsHeader -> DesktopTopPaddingWithoutHeader
        isDesktopPlatform -> DesktopHeaderHeight
        else -> with(density) { topBarHeightPx.toDp() }
    }
    val backgroundColor = if (isDesktopPlatform) Color.Transparent else MaterialTheme.colorScheme.background
    val hazeState = remember { HazeState() }
    val scrollState = rememberScrollState()
    val topEdgeFadeAlpha by remember { derivedStateOf { if (scrollState.value > 0) 1f else 0f } }

    /** Adds the new property or renames the edited one, then closes the editor; a blank or taken name keeps it open. */
    fun saveEditor() {
        val state = editorState ?: return
        val cleanedName = state.name.trim()
        if (cleanedName.isEmpty() || viewModel.isNameTaken(cleanedName, state.propertyId)) return
        val propertyId = state.propertyId
        if (propertyId == null) {
            viewModel.createProperty(cleanedName, state.valueType)
        } else if (cleanedName != state.originalName) {
            viewModel.renameProperty(propertyId, cleanedName)
        }
        editorState = null
    }

    /** Saves the desktop editor when its name can be saved, and closes it either way. */
    fun saveAndCloseDesktopEditor() {
        saveEditor()
        editorState = null
    }

    /** Renames the edited property when its typed name is filled in, free and changed, keeping the editor open. */
    fun renameEditedProperty() {
        val state = editorState ?: return
        val propertyId = state.propertyId ?: return
        val cleanedName = state.name.trim()
        if (cleanedName.isEmpty() || cleanedName == state.originalName || viewModel.isNameTaken(cleanedName, propertyId)) return
        viewModel.renameProperty(propertyId, cleanedName)
        editorState = state.copy(originalName = cleanedName)
    }

    // Renames an existing property on desktop once typing pauses; a new one is added when its menu closes.
    LaunchedEffect(editorState?.propertyId, editorState?.name) {
        if (!isDesktopPlatform) return@LaunchedEffect
        delay(EmberrDesktopMenuSaveDelay)
        renameEditedProperty()
    }

    /** Deletes the edited property from every note and closes the editor. */
    fun deleteEditedProperty() {
        val propertyId = editorState?.propertyId ?: return
        viewModel.deleteProperty(propertyId)
        editorState = null
    }

    val editorContent = @Composable { state: PropertyEditorState ->
        PropertyEditor(
            state = state,
            isNameTaken = viewModel.isNameTaken(state.name.trim(), state.propertyId),
            onNameChange = { editorState = state.copy(name = it) },
            onValueTypeChange = { editorState = state.copy(valueType = it) },
            onDeleteRequest = { editorState = state.copy(isConfirmingDelete = true) },
            onDeleteCancel = { editorState = state.copy(isConfirmingDelete = false) },
            onDeleteConfirm = { deleteEditedProperty() },
            onCancel = { editorState = null },
            onSave = { saveEditor() },
            showsCancelAndSave = !isDesktopPlatform
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState)
                .background(backgroundColor)
                .verticalScroll(scrollState)
                .padding(top = pageTopPadding, bottom = 56.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.widthIn(max = PropertiesPaneMaxWidth).fillMaxWidth()) {
                SettingsGroup(title = stringResource(Res.string.properties_built_in)) {
                    PropertyType.entries
                        .filterNot { it.isOnlyForDatabases }
                        .map { propertyType -> propertyType to propertyType.displayName() }
                        .sortedBy { (_, propertyName) -> propertyName.lowercase() }
                        .forEachIndexed { index, (propertyType, propertyName) ->
                            if (index > 0) SettingsDivider()
                            PropertyRow(
                                icon = propertyType.iconResource(),
                                name = propertyName,
                                valueTypeLabel = propertyType.valueType.displayName(),
                                onClick = null
                            )
                        }
                }
                Text(
                    text = stringResource(Res.string.properties_built_in_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                    modifier = Modifier.padding(start = 22.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
                )

                SettingsGroup(title = stringResource(Res.string.properties_custom)) {
                    customProperties.forEach { property ->
                        Box {
                            PropertyRow(
                                icon = property.valueType.iconResource(),
                                name = property.name,
                                valueTypeLabel = property.valueType.displayName(),
                                onClick = {
                                    editorState = PropertyEditorState(
                                        propertyId = property.propertyId,
                                        originalName = property.name,
                                        name = property.name,
                                        valueType = property.valueType
                                    )
                                }
                            )
                            val state = editorState
                            if (isDesktopPlatform && state != null && state.propertyId == property.propertyId) {
                                PropertyEditorMenu(onDismiss = { saveAndCloseDesktopEditor() }) { editorContent(state) }
                            }
                        }
                        SettingsDivider()
                    }
                    Box {
                        SettingsActionRow(
                            icon = painterResource(Res.drawable.plus),
                            title = stringResource(Res.string.properties_add_property),
                            onClick = {
                                editorState = PropertyEditorState(
                                    propertyId = null,
                                    originalName = "",
                                    name = "",
                                    valueType = PropertyValueType.TEXT
                                )
                            }
                        )
                        val state = editorState
                        if (isDesktopPlatform && state != null && state.propertyId == null) {
                            PropertyEditorMenu(onDismiss = { saveAndCloseDesktopEditor() }) { editorContent(state) }
                        }
                    }
                }
            }
        }

        EmberrVerticalScrollbar(
            scrollState = scrollState,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .padding(top = pageTopPadding + 8.dp, bottom = 24.dp)
        )

        if (showsHeader) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .zIndex(10f)
                    .onGloballyPositioned { coordinates -> topBarHeightPx = coordinates.size.height.toFloat() }
            ) {
                EmberrTopHeaderBar(
                    title = stringResource(Res.string.properties_title),
                    hazeState = hazeState,
                    contentPadding = topHeaderBarPadding(top = PageHeaderTopPadding, bottom = HeaderBottomPadding),
                    showBackButton = pageHasBackButton(),
                    topEdgeFadeAlpha = topEdgeFadeAlpha,
                    backTooltip = stringResource(Res.string.common_back),
                    onBackClick = onNavigateBack
                )
            }
        }

        if (!isDesktopPlatform) {
            val state = editorState
            EmberrBottomSheet(
                expanded = state != null,
                onDismiss = { editorState = null },
                title = stringResource(if (state?.propertyId == null) Res.string.properties_new_property else Res.string.properties_edit_property)
            ) {
                if (state != null) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        editorContent(state)
                    }
                }
            }
        }
    }
}

/** One property with its icon, name and value type; a click opens it when onClick is set. */
@Composable
private fun PropertyRow(
    icon: DrawableResource,
    name: String,
    valueTypeLabel: String,
    onClick: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .settingsRowSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsRowIcon(icon = painterResource(icon))
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        SettingsValuePill(label = valueTypeLabel)
        if (onClick != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                painter = painterResource(Res.drawable.chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** The desktop menu that holds a property's editor form. */
@Composable
private fun PropertyEditorMenu(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    EmberrDesktopMenu(
        expanded = true,
        onDismissRequest = onDismiss,
        modifier = Modifier.width(PropertyEditorMenuWidth)
    ) {
        CompositionLocalProvider(LocalBringIntoViewSpec provides SheetBringIntoViewSpec) {
            Column(modifier = Modifier.padding(EmberrDesktopMenuFieldPadding)) {
                content()
            }
        }
    }
}

/** The property form: name, value type (picked when new, locked after), delete when editing, extra options, and Cancel and Save unless showsCancelAndSave is off. */
@Composable
internal fun PropertyEditor(
    state: PropertyEditorState,
    isNameTaken: Boolean,
    onNameChange: (String) -> Unit,
    onValueTypeChange: (PropertyValueType) -> Unit,
    onDeleteRequest: () -> Unit,
    onDeleteCancel: () -> Unit,
    onDeleteConfirm: () -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    allowedValueTypes: List<PropertyValueType> = PropertyValueType.entries.filterNot { it.isOnlyForDatabases },
    valueTypesMaxHeight: Dp? = null,
    extraOptions: @Composable () -> Unit = {},
    showsCancelAndSave: Boolean = true
) {
    val isNew = state.propertyId == null

    if (state.isConfirmingDelete) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(Res.string.properties_delete_question, state.originalName),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EmberrButtonSecondary(text = stringResource(Res.string.common_cancel), onClick = onDeleteCancel, modifier = Modifier.weight(1f))
                EmberrButtonPrimary(text = stringResource(Res.string.common_delete), onClick = onDeleteConfirm, modifier = Modifier.weight(1f))
            }
        }
    } else {
        val nameFocusRequester = remember { FocusRequester() }

        Column(modifier = Modifier.fillMaxWidth()) {
            EmberrTextField(
                value = state.name,
                onValueChange = onNameChange,
                placeholder = stringResource(Res.string.properties_property_name),
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .fillMaxWidth()
                    .focusRequester(nameFocusRequester),
                onSubmit = onSave
            )
            if (isNameTaken) {
                Text(
                    text = stringResource(Res.string.properties_name_taken),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(start = 4.dp, top = 6.dp)
                )
            }

            Text(
                text = stringResource(Res.string.properties_value_type),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 6.dp)
            )
            if (isNew) {
                Column(
                    modifier = if (valueTypesMaxHeight == null) {
                        Modifier
                    } else {
                        Modifier.heightIn(max = valueTypesMaxHeight).verticalScroll(rememberScrollState())
                    }
                ) {
                    allowedValueTypes.forEach { valueType ->
                        val isSelected = valueType == state.valueType
                        val valueTypeIcon = @Composable {
                            Icon(
                                painter = painterResource(valueType.iconResource()),
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        if (isDesktopPlatform) {
                            EmberrDesktopMenuOption(
                                label = valueType.displayName(),
                                isSelected = isSelected,
                                onClick = { onValueTypeChange(valueType) },
                                icon = valueTypeIcon,
                                outerHorizontalPadding = 0.dp
                            )
                        } else {
                            EmberrBottomSheetOption(
                                label = valueType.displayName(),
                                isSelected = isSelected,
                                onClick = { onValueTypeChange(valueType) },
                                icon = valueTypeIcon,
                                outerHorizontalPadding = 0.dp
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = state.valueType.displayName(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 4.dp)
                )
                Text(
                    text = stringResource(Res.string.properties_value_type_locked),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                    modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                )
                val deleteIcon = @Composable {
                    Icon(
                        painter = painterResource(Res.drawable.trash),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (isDesktopPlatform) {
                    EmberrDesktopMenuOption(
                        label = stringResource(Res.string.properties_delete_property),
                        onClick = onDeleteRequest,
                        modifier = Modifier.padding(top = 8.dp),
                        icon = deleteIcon,
                        outerHorizontalPadding = 0.dp,
                        labelColor = MaterialTheme.colorScheme.error
                    )
                } else {
                    EmberrBottomSheetOption(
                        label = stringResource(Res.string.properties_delete_property),
                        onClick = onDeleteRequest,
                        modifier = Modifier.padding(top = 8.dp),
                        icon = deleteIcon,
                        outerHorizontalPadding = 0.dp,
                        labelColor = MaterialTheme.colorScheme.error
                    )
                }
            }

            extraOptions()

            if (showsCancelAndSave) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = PropertyEditorButtonsTopPadding),
                    horizontalArrangement = Arrangement.spacedBy(PropertyEditorButtonGap)
                ) {
                    EmberrButtonSecondary(text = stringResource(Res.string.common_cancel), onClick = onCancel, modifier = Modifier.weight(1f))
                    EmberrButtonPrimary(
                        text = stringResource(if (isNew) Res.string.properties_add else Res.string.common_save),
                        onClick = onSave,
                        modifier = Modifier.weight(1f),
                        enabled = state.name.isNotBlank() && !isNameTaken
                    )
                }
            }
        }

        // Puts the cursor in the name field when the editor opens on desktop.
        LaunchedEffect(Unit) {
            if (isDesktopPlatform) runCatching { nameFocusRequester.requestFocus() }
        }
    }
}
