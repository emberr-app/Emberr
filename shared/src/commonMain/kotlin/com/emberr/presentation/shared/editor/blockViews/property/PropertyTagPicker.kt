// The tag picker for tag properties: search, pick, create, reorder, rename, recolor and delete tags, as a desktop menu or phone sheet.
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import com.emberr.presentation.shared.editor.components.DesktopCursor
import com.emberr.presentation.shared.editor.components.desktopPointerCursor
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
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuFieldPadding
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuRowInnerPadding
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
private val DesktopTagMenuSidePadding = 8.dp
private val TagSheetSidePadding = 20.dp
private val TagRowHeight get() = if (isDesktopPlatform) 38.dp else 48.dp
private val PhoneTagRowInnerPadding = PaddingValues(8.dp)
private val TagHandleZoneWidth get() = if (isDesktopPlatform) 32.dp else 40.dp
private val TagHandleIconSize = 20.dp
private const val MovingTagRowAlpha = 0.08f
private val AndroidTagEditorSectionSpacing = 28.dp
private val TagEditorButtonGap = 12.dp
private val PhoneTagHintHorizontalPadding = 8.dp
private val PhoneTagHintVerticalPadding = 10.dp

/** A tag rename typed in the desktop editor that is still being saved. */
private data class TagRenameBeingSaved(val oldName: String, val newName: String)

/** The tag's background: its custom color, its chosen palette color, or a palette color picked from its name. */
fun propertyTagColor(tagName: String, isDarkTheme: Boolean, colorName: String? = null): Color {
    val customColor = savedCustomColorOrNull(colorName)
    if (customColor != null) return customColor
    val colors = HighlightColor.entries
    val chosenColor = colorName?.let { name -> colors.firstOrNull { it.storageName == name } }
    return (chosenColor ?: colors[tagName.lowercase().hashCode().mod(colors.size)]).backgroundFor(isDarkTheme)
}

/** A small rounded chip with the tag's name, or shownName in its place, on the tag's color. */
@Composable
fun PropertyTagChip(
    tagName: String,
    modifier: Modifier = Modifier,
    tagPoolKey: String? = null,
    textStyle: TextStyle = MaterialTheme.typography.labelSmall,
    shownName: String = tagName
) {
    val colorName = rememberPropertyTagColorName(tagPoolKey, tagName)
    val backgroundColor = propertyTagColor(tagName, LocalAppIsDark.current, colorName)
    val hasCustomColor = savedCustomColorOrNull(colorName) != null
    Text(
        text = shownName,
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

/** Picks one or many tags from the property's tag pool, with search, create, reorder and a tag editor beside each row. */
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
    var renameBeingSaved by remember { mutableStateOf<TagRenameBeingSaved?>(null) }
    var savedOrderOverride by remember { mutableStateOf<List<String>?>(null) }
    val reorder = rememberRowReorderState(estimatedRowHeight = TagRowHeight)

    val allTagNames = (savedTags.map { it.name } + selectedTags).distinctBy { it.lowercase() }
    val orderedTagNames = savedOrderOverride ?: allTagNames
    val cleanedSearch = cleanPropertyTagName(searchText)
    val matchingTagNames = orderedTagNames.filter { cleanedSearch.isEmpty() || it.contains(cleanedSearch, ignoreCase = true) }
    val canReorderTags = cleanedSearch.isEmpty() && matchingTagNames.size > 1
    val displayedTagNames = reorder.displayedOrder(matchingTagNames)
    val canCreateTag = cleanedSearch.isNotEmpty() && allTagNames.none { it.equals(cleanedSearch, ignoreCase = true) }

    /** Whether another tag than oldName already uses newName, ignoring capitals. */
    fun isTagNameTakenByAnother(oldName: String, newName: String): Boolean =
        allTagNames.any { !it.equals(oldName, ignoreCase = true) && it.equals(newName, ignoreCase = true) }

    val cleanedEditedName = cleanPropertyTagName(editedTagName)
    val tagNameBeingEdited = tagBeingEdited
    val editedNameIsTaken = tagNameBeingEdited != null && isTagNameTakenByAnother(tagNameBeingEdited, cleanedEditedName)
    val canSaveRename = cleanedEditedName.isNotEmpty() && !editedNameIsTaken

    // Drops the dragged order once the saved tags catch up with it, or when tags were added or removed.
    LaunchedEffect(savedTags) {
        val pendingOrder = savedOrderOverride?.map { it.lowercase() } ?: return@LaunchedEffect
        val currentOrder = allTagNames.map { it.lowercase() }
        if (currentOrder == pendingOrder || currentOrder.toSet() != pendingOrder.toSet()) {
            savedOrderOverride = null
        }
    }

    // Stops showing a rename in its row once the saved tags have the new name.
    LaunchedEffect(savedTags) {
        val rename = renameBeingSaved ?: return@LaunchedEffect
        if (savedTags.any { it.name == rename.newName }) renameBeingSaved = null
    }

    /** The name a tag row shows: on desktop the name typed in its editor, then the new name until the rename is saved. */
    fun shownNameOf(tagName: String): String {
        if (isDesktopPlatform && tagName == tagBeingEdited && canSaveRename) return cleanedEditedName
        val rename = renameBeingSaved
        if (rename != null && rename.oldName == tagName) return rename.newName
        return tagName
    }

    /** Whether the tag is picked, ignoring letter case. */
    fun isSelected(tagName: String) = selectedTags.any { it.equals(tagName, ignoreCase = true) }

    /** Shows the dropped order at once and saves it. */
    fun saveTagOrder(orderedNames: List<String>) {
        savedOrderOverride = orderedNames
        // Saves the order in the app scope, so it finishes even if the menu closes.
        appScope.launch {
            try {
                propertyRepository.reorderPropertyTags(tagPoolKey, orderedNames)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    /** Picks or unpicks the tag; with only one tag allowed, it replaces the pick and closes the picker. */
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

    /** Saves the typed tag, picks it and clears the search. */
    fun createTagFromSearch() {
        val newTagName = cleanedSearch
        // Saves the tag in the app scope, so it finishes even if the menu closes.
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

    /** Opens the editor for the tag with its name filled in. */
    fun openTagEditor(tagName: String) {
        tagBeingEdited = tagName
        editedTagName = tagName
        isConfirmingTagDelete = false
    }

    /** Closes the tag editor and its delete confirmation. */
    fun closeTagEditor() {
        tagBeingEdited = null
        isConfirmingTagDelete = false
    }

    /** Renames the tag, or removes it when newName is null, in open notes first and then in the saved notes. */
    fun changeTagInEveryNote(oldName: String, newName: String?) {
        ActiveEditorRegistry.rewriteBlocksInOpenEditors { block, now ->
            block.withPropertyTagReplaced(tagPoolKey, oldName, newName, now)
        }
        // Saves open notes first, then renames or deletes the tag everywhere, on the main thread the editors use.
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

    /** Saves the tag's color; null goes back to the color picked from its name. */
    fun chooseTagColor(tagName: String, colorName: String?) {
        // Saves the color in the app scope, so it finishes even if the menu closes.
        appScope.launch {
            try {
                propertyRepository.setPropertyTagColor(tagPoolKey, tagName, colorName)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    /** Closes the editor and renames the tag everywhere when the new name is valid and different. */
    fun saveRename(closeEditorAnd: (() -> Unit) -> Unit) {
        val oldName = tagBeingEdited ?: return
        if (!canSaveRename) return
        val newName = cleanedEditedName
        closeEditorAnd {
            if (newName != oldName) changeTagInEveryNote(oldName, newName)
        }
    }

    /** Renames the tag everywhere when the name typed in its editor is filled in, different and not taken. */
    fun renameTagOnClose(oldName: String) {
        val newName = cleanPropertyTagName(editedTagName)
        if (newName.isEmpty() || isTagNameTakenByAnother(oldName, newName) || newName == oldName) return
        renameBeingSaved = TagRenameBeingSaved(oldName = oldName, newName = newName)
        changeTagInEveryNote(oldName, newName)
    }

    /** Closes the editor and removes the tag from every note, dropping any name typed in the editor. */
    fun deleteEditedTag(closeEditorAnd: (() -> Unit) -> Unit) {
        val tagName = tagBeingEdited ?: return
        editedTagName = tagName
        closeEditorAnd { changeTagInEveryNote(tagName, null) }
    }

    /** On Enter: creates the typed tag if it's new, else picks the first match and clears the search. */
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
                                    shownName = shownNameOf(tagName),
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
                                        onSave = {
                                            if (!isDesktopPlatform) {
                                                saveRename(closeEditorAnd)
                                            } else if (!editedNameIsTaken) {
                                                closeEditorAnd { }
                                            }
                                        },
                                        onCancel = { closeEditorAnd { } },
                                        onDeleteConfirmed = { deleteEditedTag(closeEditorAnd) },
                                        onDesktopClose = { renameTagOnClose(oldName = tagName) },
                                        showsCancelAndSave = !isDesktopPlatform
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
                modifier = if (isDesktopPlatform) {
                    Modifier.padding(EmberrDesktopMenuRowInnerPadding)
                } else {
                    Modifier.padding(horizontal = PhoneTagHintHorizontalPadding, vertical = PhoneTagHintVerticalPadding)
                }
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
                    modifier = Modifier
                        .padding(vertical = EmberrDesktopMenuFieldPadding.calculateTopPadding())
                        .focusRequester(searchFocusRequester)
                        .fillMaxWidth(),
                    onSubmit = { submitSearch() }
                )
                tagRows()
            }
            // Puts the cursor in the search field when the menu opens.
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

/** One layer of the picker: a desktop menu or a phone sheet with the title and optional header button. */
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
                Column(modifier = Modifier.padding(horizontal = DesktopTagMenuSidePadding)) {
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

/** One tag row: an optional drag handle, the chip, a check when picked and the edit pencil. */
@Composable
private fun PropertyTagOptionRow(
    tagName: String,
    shownName: String,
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
                modifier = Modifier
                    .width(TagHandleZoneWidth)
                    .height(TagRowHeight)
                    .desktopPointerCursor(DesktopCursor.HAND),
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
                .padding(if (isDesktopPlatform) EmberrDesktopMenuRowInnerPadding else PhoneTagRowInnerPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                PropertyTagChip(tagName = tagName, tagPoolKey = tagPoolKey, shownName = shownName)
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

/** The tag editor: name and color, plus a Delete row on desktop and Cancel and Save unless showsCancelAndSave is off. */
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
    onDeleteConfirmed: () -> Unit,
    onDesktopClose: () -> Unit,
    showsCancelAndSave: Boolean = true
) {
    val nameFocusRequester = remember { FocusRequester() }
    val latestOnDesktopClose by rememberUpdatedState(onDesktopClose)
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
        if (showsCancelAndSave) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = AndroidTagEditorSectionSpacing),
                horizontalArrangement = Arrangement.spacedBy(TagEditorButtonGap)
            ) {
                EmberrButtonSecondary(text = stringResource(Res.string.common_cancel), onClick = onCancel, modifier = Modifier.weight(1f))
                EmberrButtonPrimary(text = stringResource(Res.string.common_save), onClick = onSave, modifier = Modifier.weight(1f), enabled = canSave)
            }
        }
    }

    // Saves the typed name when the desktop editor closes, whether by Enter, Esc or a click outside.
    DisposableEffect(Unit) {
        onDispose {
            if (isDesktopPlatform) latestOnDesktopClose()
        }
    }

    // Puts the cursor in the name field when the editor opens on desktop.
    LaunchedEffect(Unit) {
        if (isDesktopPlatform) runCatching { nameFocusRequester.requestFocus() }
    }
}

/** The red Delete tag row that opens the delete confirmation on desktop. */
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

/** The layer that asks before deleting the tag. */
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

/** The delete question with Cancel and Delete buttons. */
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

/** The row that creates the typed tag, showing it as a chip. */
@Composable
private fun CreatePropertyTagRow(tagName: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = TagRowHeight)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(if (isDesktopPlatform) EmberrDesktopMenuRowInnerPadding else PhoneTagRowInnerPadding),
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
