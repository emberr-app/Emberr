@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.emberr.presentation.shared.editor.blockViews.property

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.domain.model.cleanPropertyTagName
import com.emberr.domain.model.withPropertyTagReplaced
import com.emberr.domain.repository.PropertyRepository
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheetAction
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrDesktopSubmenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopSubmenuPlacement
import com.emberr.presentation.shared.components.sheets.EmberrSearchSheetBody
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.shared.components.buttons.NoRippleIndicationNodeFactory
import com.emberr.presentation.shared.components.sheets.SheetBringIntoViewSpec
import com.emberr.presentation.shared.components.colorpicker.readableTextColorOn
import com.emberr.presentation.shared.components.colorpicker.savedCustomColorOrNull
import com.emberr.presentation.shared.components.drag.reorderGestures
import com.emberr.presentation.shared.components.drag.reorderRowMotion
import com.emberr.presentation.shared.components.drag.rememberRowReorderState
import com.emberr.presentation.shared.editor.ActiveEditorRegistry
import com.emberr.ui.theme.HighlightColor
import com.emberr.ui.theme.LocalAppIsDark
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.check
import emberr.shared.generated.resources.pen
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_delete
import emberr.shared.generated.resources.common_save
import emberr.shared.generated.resources.property_color
import emberr.shared.generated.resources.property_create
import emberr.shared.generated.resources.property_delete_tag
import emberr.shared.generated.resources.property_delete_tag_message
import emberr.shared.generated.resources.property_edit_tag
import emberr.shared.generated.resources.property_edit_tag_named
import emberr.shared.generated.resources.property_reorder_tag
import emberr.shared.generated.resources.property_selected
import emberr.shared.generated.resources.property_tag_create_hint
import emberr.shared.generated.resources.property_tag_name
import emberr.shared.generated.resources.property_tag_name_taken
import emberr.shared.generated.resources.property_tag_search_or_create
import emberr.shared.generated.resources.property_tag_search_or_create_ellipsis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.core.qualifier.named

private val DesktopTagMenuWidth = 260.dp
private val TagSheetSidePadding = 20.dp
private val TagRowHeight get() = if (isDesktopPlatform) 40.dp else 48.dp
private val TagHandleZoneWidth get() = if (isDesktopPlatform) 32.dp else 40.dp
private val TagHandleIconSize = 20.dp
private const val MovingTagRowAlpha = 0.08f
private val AndroidTagEditorSectionSpacing = 28.dp

fun propertyTagColor(tagName: String, isDarkTheme: Boolean, colorName: String? = null): Color {
    val customColor = savedCustomColorOrNull(colorName)
    if (customColor != null) return customColor
    val colors = HighlightColor.entries
    val chosenColor = colorName?.let { name -> colors.firstOrNull { it.storageName == name } }
    return (chosenColor ?: colors[tagName.lowercase().hashCode().mod(colors.size)]).backgroundFor(isDarkTheme)
}

@Composable
fun PropertyTagChip(
    tagName: String,
    modifier: Modifier = Modifier,
    tagPoolKey: String? = null,
    textStyle: TextStyle = MaterialTheme.typography.labelSmall
) {
    val colorName = rememberPropertyTagColorName(tagPoolKey, tagName)
    val backgroundColor = propertyTagColor(tagName, LocalAppIsDark.current, colorName)
    val hasCustomColor = savedCustomColorOrNull(colorName) != null
    Text(
        text = tagName,
        style = textStyle,
        color = if (hasCustomColor) readableTextColorOn(backgroundColor) else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(backgroundColor)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

@Composable
fun PropertyTagPicker(
    tagPoolKey: String,
    title: String,
    allowsManyTags: Boolean,
    selectedTags: List<String>,
    onDismiss: () -> Unit,
    onSelectedTagsChange: (List<String>) -> Unit
) {
    val propertyRepository = koinInject<PropertyRepository>()
    val savedTags by remember(tagPoolKey) { propertyRepository.getPropertyTags(tagPoolKey) }
        .collectAsState(initial = emptyList())
    val appScope = koinInject<CoroutineScope>(qualifier = named("AppScope"))
    var searchText by remember { mutableStateOf("") }
    var tagBeingEdited by remember { mutableStateOf<String?>(null) }
    var editedTagName by remember { mutableStateOf("") }
    var isConfirmingTagDelete by remember { mutableStateOf(false) }
    var savedOrderOverride by remember { mutableStateOf<List<String>?>(null) }
    val reorder = rememberRowReorderState(estimatedRowHeight = TagRowHeight)

    val allTagNames = (savedTags.map { it.name } + selectedTags).distinctBy { it.lowercase() }
    val orderedTagNames = savedOrderOverride ?: allTagNames
    val cleanedSearch = cleanPropertyTagName(searchText)
    val matchingTagNames = orderedTagNames.filter { cleanedSearch.isEmpty() || it.contains(cleanedSearch, ignoreCase = true) }
    val canReorderTags = cleanedSearch.isEmpty() && matchingTagNames.size > 1
    val displayedTagNames = reorder.displayedOrder(matchingTagNames)
    val canCreateTag = cleanedSearch.isNotEmpty() && allTagNames.none { it.equals(cleanedSearch, ignoreCase = true) }

    val cleanedEditedName = cleanPropertyTagName(editedTagName)
    val editedNameIsTaken = tagBeingEdited?.let { oldName ->
        allTagNames.any { !it.equals(oldName, ignoreCase = true) && it.equals(cleanedEditedName, ignoreCase = true) }
    } ?: false
    val canSaveRename = cleanedEditedName.isNotEmpty() && !editedNameIsTaken

    LaunchedEffect(savedTags) {
        val pendingOrder = savedOrderOverride?.map { it.lowercase() } ?: return@LaunchedEffect
        val currentOrder = allTagNames.map { it.lowercase() }
        if (currentOrder == pendingOrder || currentOrder.toSet() != pendingOrder.toSet()) {
            savedOrderOverride = null
        }
    }

    fun isSelected(tagName: String) = selectedTags.any { it.equals(tagName, ignoreCase = true) }

    fun saveTagOrder(orderedNames: List<String>) {
        savedOrderOverride = orderedNames
        appScope.launch {
            try {
                propertyRepository.reorderPropertyTags(tagPoolKey, orderedNames)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun toggleTag(tagName: String) {
        if (allowsManyTags) {
            val updatedTags = if (isSelected(tagName)) {
                selectedTags.filterNot { it.equals(tagName, ignoreCase = true) }
            } else {
                selectedTags + tagName
            }
            onSelectedTagsChange(updatedTags)
        } else {
            onSelectedTagsChange(if (isSelected(tagName)) emptyList() else listOf(tagName))
            onDismiss()
        }
    }

    fun createTagFromSearch() {
        val newTagName = cleanedSearch
        appScope.launch {
            try {
                propertyRepository.createPropertyTag(tagPoolKey, newTagName)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        searchText = ""
        toggleTag(newTagName)
    }

    fun openTagEditor(tagName: String) {
        tagBeingEdited = tagName
        editedTagName = tagName
        isConfirmingTagDelete = false
    }

    fun closeTagEditor() {
        tagBeingEdited = null
        isConfirmingTagDelete = false
    }

    fun changeTagInEveryNote(oldName: String, newName: String?) {
        ActiveEditorRegistry.rewriteBlocksInOpenEditors { block, now ->
            block.withPropertyTagReplaced(tagPoolKey, oldName, newName, now)
        }
        appScope.launch(Dispatchers.Main) {
            try {
                ActiveEditorRegistry.flushAllPending()
                if (newName == null) {
                    propertyRepository.deletePropertyTag(tagPoolKey, oldName)
                } else {
                    propertyRepository.renamePropertyTag(tagPoolKey, oldName, newName)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun chooseTagColor(tagName: String, colorName: String?) {
        appScope.launch {
            try {
                propertyRepository.setPropertyTagColor(tagPoolKey, tagName, colorName)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun saveRename(closeEditorAnd: (() -> Unit) -> Unit) {
        val oldName = tagBeingEdited ?: return
        if (!canSaveRename) return
        val newName = cleanedEditedName
        closeEditorAnd {
            if (newName != oldName) changeTagInEveryNote(oldName, newName)
        }
    }

    fun deleteEditedTag(closeEditorAnd: (() -> Unit) -> Unit) {
        val tagName = tagBeingEdited ?: return
        closeEditorAnd { changeTagInEveryNote(tagName, null) }
    }

    fun submitSearch() {
        when {
            canCreateTag -> createTagFromSearch()
            matchingTagNames.isNotEmpty() -> {
                toggleTag(matchingTagNames.first())
                searchText = ""
            }
        }
    }

    val tagRows = @Composable {
        Column(
            modifier = Modifier.fillMaxWidth().reorderGestures(
                state = reorder,
                keys = matchingTagNames,
                handleZoneWidth = TagHandleZoneWidth,
                isEnabled = canReorderTags,
                onDropped = ::saveTagOrder
            )
        ) {
            displayedTagNames.forEachIndexed { index, tagName ->
                key(tagName) {
                    Box(
                        modifier = Modifier.fillMaxWidth().reorderRowMotion(index, tagName, reorder)
                    ) {
                        EmberrDesktopSubmenuPlacement(
                            isFocusable = true,
                            onPressedInside = {},
                            onPointerInside = {},
                            menuWidthEstimate = DesktopTagMenuWidth,
                            anchor = {
                                PropertyTagOptionRow(
                                    tagName = tagName,
                                    tagPoolKey = tagPoolKey,
                                    isSelected = isSelected(tagName),
                                    showsReorderHandle = canReorderTags,
                                    isBeingMoved = tagName == reorder.draggedKey,
                                    onClick = { toggleTag(tagName) },
                                    onEdit = { openTagEditor(tagName) }
                                )
                            }
                        ) {
                            if (tagName == tagBeingEdited) {
                                PropertyTagLayer(
                                    title = stringResource(Res.string.property_edit_tag),
                                    onDismiss = { closeTagEditor() },
                                    headerAction = if (isDesktopPlatform) {
                                        null
                                    } else {
                                        EmberrBottomSheetAction(
                                            icon = painterResource(Res.drawable.trash),
                                            contentDescription = stringResource(Res.string.common_delete),
                                            tint = MaterialTheme.colorScheme.error,
                                            tooltip = stringResource(Res.string.property_delete_tag),
                                            onClick = { isConfirmingTagDelete = true }
                                        )
                                    }
                                ) { closeEditorAnd ->
                                    EditTagContent(
                                        originalTagName = tagName,
                                        colorName = savedTags.firstOrNull { it.name.equals(tagName, ignoreCase = true) }?.colorName,
                                        onColorChosen = { colorName -> chooseTagColor(tagName, colorName) },
                                        tagName = editedTagName,
                                        onTagNameChange = { editedTagName = it },
                                        isNameTaken = editedNameIsTaken,
                                        canSave = canSaveRename,
                                        onSave = { saveRename(closeEditorAnd) },
                                        onCancel = { closeEditorAnd { } },
                                        onDeleteConfirmed = { deleteEditedTag(closeEditorAnd) }
                                    )
                                    if (!isDesktopPlatform && isConfirmingTagDelete) {
                                        DeleteTagConfirmationLayer(
                                            tagName = tagName,
                                            onDismiss = { isConfirmingTagDelete = false },
                                            onDeleteConfirmed = { deleteEditedTag(closeEditorAnd) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (canCreateTag) {
            CreatePropertyTagRow(tagName = cleanedSearch, onClick = { createTagFromSearch() })
        }

        if (matchingTagNames.isEmpty() && !canCreateTag) {
            Text(
                text = stringResource(Res.string.property_tag_create_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
            )
        }
    }

    PropertyTagLayer(title = title, onDismiss = onDismiss, hasSearchBar = true) { _ ->
        if (isDesktopPlatform) {
            val searchFocusRequester = remember { FocusRequester() }
            Column(modifier = Modifier.fillMaxWidth()) {
                EmberrTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    placeholder = stringResource(Res.string.property_tag_search_or_create_ellipsis),
                    modifier = Modifier.focusRequester(searchFocusRequester).fillMaxWidth(),
                    onSubmit = { submitSearch() }
                )
                Spacer(modifier = Modifier.height(8.dp))
                tagRows()
            }
            LaunchedEffect(Unit) {
                runCatching { searchFocusRequester.requestFocus() }
            }
        } else {
            CompositionLocalProvider(
                LocalIndication provides NoRippleIndicationNodeFactory,
                LocalRippleConfiguration provides null
            ) {
                EmberrSearchSheetBody(
                    searchText = searchText,
                    onSearchTextChange = { searchText = it },
                    placeholder = stringResource(Res.string.property_tag_search_or_create),
                    contentHorizontalPadding = TagSheetSidePadding,
                    onSubmit = { submitSearch() }
                ) {
                    tagRows()
                }
            }
        }
    }
}

@Composable
private fun PropertyTagLayer(
    title: String,
    onDismiss: () -> Unit,
    hasSearchBar: Boolean = false,
    headerAction: EmberrBottomSheetAction? = null,
    content: @Composable ColumnScope.(closeAnd: (() -> Unit) -> Unit) -> Unit
) {
    if (isDesktopPlatform) {
        EmberrDesktopMenu(
            expanded = true,
            onDismissRequest = onDismiss,
            modifier = Modifier.width(DesktopTagMenuWidth)
        ) {
            CompositionLocalProvider(LocalBringIntoViewSpec provides SheetBringIntoViewSpec) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                    content { action ->
                        action()
                        onDismiss()
                    }
                }
            }
        }
    } else {
        EmberrBottomSheet(
            expanded = true,
            onDismiss = onDismiss,
            title = title,
            headerAction = headerAction,
            contentHorizontalPadding = if (hasSearchBar) 0.dp else TagSheetSidePadding,
            scrollsContent = !hasSearchBar
        ) { closeAnd ->
            if (hasSearchBar) {
                content(closeAnd)
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    content(closeAnd)
                }
            }
        }
    }
}

@Composable
private fun PropertyTagOptionRow(
    tagName: String,
    tagPoolKey: String,
    isSelected: Boolean,
    showsReorderHandle: Boolean,
    isBeingMoved: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (isBeingMoved) {
                    Modifier
                        .background(MaterialTheme.colorScheme.surface)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = MovingTagRowAlpha))
                } else {
                    Modifier
                }
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showsReorderHandle) {
            Box(
                modifier = Modifier.width(TagHandleZoneWidth).height(TagRowHeight),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.DragIndicator,
                    contentDescription = stringResource(Res.string.property_reorder_tag),
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                    modifier = Modifier.size(TagHandleIconSize)
                )
            }
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = TagRowHeight)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                PropertyTagChip(tagName = tagName, tagPoolKey = tagPoolKey)
            }
            if (isSelected) {
                Icon(
                    painter = painterResource(Res.drawable.check),
                    contentDescription = stringResource(Res.string.property_selected),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconTooltip(text = stringResource(Res.string.property_edit_tag)) {
                Icon(
                    painter = painterResource(Res.drawable.pen),
                    contentDescription = stringResource(Res.string.property_edit_tag_named, tagName),
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onEdit)
                        .padding(4.dp)
                        .size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun EditTagContent(
    originalTagName: String,
    colorName: String?,
    onColorChosen: (String?) -> Unit,
    tagName: String,
    onTagNameChange: (String) -> Unit,
    isNameTaken: Boolean,
    canSave: Boolean,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    onDeleteConfirmed: () -> Unit
) {
    val nameFocusRequester = remember { FocusRequester() }
    val colorSectionSidePadding = 4.dp

    Column(modifier = Modifier.fillMaxWidth()) {
        EmberrTextField(
            value = tagName,
            onValueChange = onTagNameChange,
            placeholder = stringResource(Res.string.property_tag_name),
            modifier = Modifier.fillMaxWidth().focusRequester(nameFocusRequester),
            onSubmit = onSave
        )
        if (isNameTaken) {
            Text(
                text = stringResource(Res.string.property_tag_name_taken),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp)
            )
        }
        Text(
            text = stringResource(Res.string.property_color),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(start = colorSectionSidePadding, top = if (isDesktopPlatform) 12.dp else AndroidTagEditorSectionSpacing, bottom = 8.dp)
        )
        PropertyTagColorChoices(
            tagName = originalTagName,
            selectedColorName = colorName,
            onColorChosen = onColorChosen,
            modifier = Modifier.padding(horizontal = colorSectionSidePadding)
        )
        if (isDesktopPlatform) {
            EmberrDesktopSubmenu(
                modifier = Modifier.padding(top = 8.dp),
                menuWidthEstimate = DesktopTagMenuWidth,
                anchor = { openConfirmation, _ -> DeleteTagOption(onClick = openConfirmation) }
            ) { isSubmenuOpen, closeConfirmation ->
                if (isSubmenuOpen) {
                    DeleteTagConfirmationLayer(
                        tagName = originalTagName,
                        onDismiss = closeConfirmation,
                        onDeleteConfirmed = onDeleteConfirmed
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = if (isDesktopPlatform) 4.dp else AndroidTagEditorSectionSpacing),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EmberrButtonSecondary(text = stringResource(Res.string.common_cancel), onClick = onCancel, modifier = Modifier.weight(1f))
            EmberrButtonPrimary(text = stringResource(Res.string.common_save), onClick = onSave, modifier = Modifier.weight(1f), enabled = canSave)
        }
    }

    LaunchedEffect(Unit) {
        if (isDesktopPlatform) runCatching { nameFocusRequester.requestFocus() }
    }
}

@Composable
private fun DeleteTagOption(onClick: () -> Unit) {
    EmberrDesktopMenuOption(
        label = stringResource(Res.string.property_delete_tag),
        onClick = onClick,
        icon = {
            Icon(
                painter = painterResource(Res.drawable.trash),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
        },
        outerHorizontalPadding = 0.dp,
        labelColor = MaterialTheme.colorScheme.error
    )
}

@Composable
private fun DeleteTagConfirmationLayer(tagName: String, onDismiss: () -> Unit, onDeleteConfirmed: () -> Unit) {
    PropertyTagLayer(
        title = stringResource(Res.string.property_delete_tag),
        onDismiss = onDismiss
    ) { closeConfirmationAnd ->
        DeleteTagConfirmation(
            tagName = tagName,
            onCancel = { closeConfirmationAnd { } },
            onDelete = { closeConfirmationAnd(onDeleteConfirmed) }
        )
    }
}

@Composable
private fun DeleteTagConfirmation(tagName: String, onCancel: () -> Unit, onDelete: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(Res.string.property_delete_tag_message, tagName),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EmberrButtonSecondary(text = stringResource(Res.string.common_cancel), onClick = onCancel, modifier = Modifier.weight(1f))
            EmberrButtonPrimary(text = stringResource(Res.string.common_delete), onClick = onDelete, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun CreatePropertyTagRow(tagName: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (!isDesktopPlatform) Modifier.heightIn(min = 48.dp) else Modifier)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(Res.drawable.plus),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(Res.string.property_create),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.width(8.dp))
        PropertyTagChip(tagName = tagName)
    }
}
