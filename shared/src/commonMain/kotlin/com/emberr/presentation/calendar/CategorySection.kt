// The calendar's category list: show or hide dots, and the menus or sheets that add, edit and delete categories.
package com.emberr.presentation.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emberr.data.local.room.entity.SpaceEntity
import com.emberr.domain.calendar.NO_CATEGORY_VISIBILITY_KEY
import com.emberr.domain.calendar.TASKS_VISIBILITY_KEY
import com.emberr.domain.calendar.spaceVisibilityKeyFor
import com.emberr.domain.model.CategoryPastelPalette
import com.emberr.domain.people.BIRTHDAYS_CATEGORY_ID
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.settings.components.SettingsActionRow
import com.emberr.presentation.settings.components.SettingsDivider
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheetAction
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonDanger
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.colorpicker.EmberrColorSwatchRow
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuFieldPadding
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.menus.MenuAtTap
import com.emberr.presentation.shared.components.menus.menuTapAnchor
import com.emberr.presentation.shared.components.menus.rememberMenuTapAnchor
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuSaveDelay
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.shared.components.text.shownCategoryName
import com.emberr.presentation.shared.components.text.shownSpaceName
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_add
import emberr.shared.generated.resources.calendar_add_category
import emberr.shared.generated.resources.calendar_categories
import emberr.shared.generated.resources.calendar_category_already_exists
import emberr.shared.generated.resources.calendar_category_name
import emberr.shared.generated.resources.calendar_color
import emberr.shared.generated.resources.calendar_delete_category
import emberr.shared.generated.resources.calendar_edit_category
import emberr.shared.generated.resources.calendar_no_category_title
import emberr.shared.generated.resources.calendar_show_tasks
import emberr.shared.generated.resources.calendar_spaces
import emberr.shared.generated.resources.calendar_tasks
import emberr.shared.generated.resources.calendar_untitled_space
import emberr.shared.generated.resources.chevron_right
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_delete
import emberr.shared.generated.resources.common_save
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.trash
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.shared.components.dialogs.EmberrAlertDialog
import org.jetbrains.compose.resources.pluralStringResource
import emberr.shared.generated.resources.calendar_delete_category_and_contents
import emberr.shared.generated.resources.calendar_delete_category_notes_line
import emberr.shared.generated.resources.calendar_delete_category_only
import emberr.shared.generated.resources.calendar_delete_category_question
import emberr.shared.generated.resources.calendar_items_use_category
import com.emberr.domain.util.system.showNativeToast
import emberr.shared.generated.resources.calendar_clear
import emberr.shared.generated.resources.calendar_clear_all
import emberr.shared.generated.resources.calendar_clear_items_in_category_question
import emberr.shared.generated.resources.calendar_clear_items_without_category_question
import emberr.shared.generated.resources.calendar_nothing_to_clear
import emberr.shared.generated.resources.calendar_convert_tasks_in_category_question
import emberr.shared.generated.resources.calendar_convert_tasks_leave_notes
import emberr.shared.generated.resources.calendar_convert_tasks_to_events
import emberr.shared.generated.resources.calendar_no_tasks_to_convert
import emberr.shared.generated.resources.eraser
import androidx.compose.ui.draw.clip

private val CategoryMenuWidth = 320.dp
private val CategoryMenuHeaderHeight = 32.dp
private val CategoryMenuContentInset = 6.dp
private val CategoryEditorSectionSpacing = 16.dp
private val CategoryEditorLabelSpacing = 8.dp
private val CategoryEditorButtonsSpacing = 24.dp
private val CategoryEditorStackedButtonsSpacing = 10.dp
private val CategoryEditorButtonGap = 12.dp
private val SuggestedCategoryColorHexes = listOf("#FFADAD", "#FDFFB6", "#CAFFBF", "#A0C4FF", "#BDB2FF")

/** The category menu's typed values: categoryId is null for a new category, which on desktop is saved under newCategoryId. */
private data class CategoryEditorState(
    val categoryId: String?,
    val name: String,
    val colorHex: String,
    val newCategoryId: String? = null
) {
    /** The id to save under: the edited category's, or the new one's on desktop; null for a new category on the phone. */
    val idToSave: String? get() = categoryId ?: newCategoryId
}

/** Makes the id for a category created from the desktop Add menu. */
@OptIn(ExperimentalUuidApi::class)
private fun newCategoryId(): String = Uuid.random().toString()

/** The calendar settings section that lists categories, tasks and spaces, lets you show or hide them, add, edit or delete categories, and turn a category's tasks into events. */
@Composable
fun CategorySection(
    categories: List<CalendarCategory>,
    onAddCategory: (name: String, colorHex: String) -> Unit,
    onUpdateCategory: (id: String, name: String, colorHex: String) -> Unit,
    onDeleteCategory: (id: String) -> Unit,
    countItemsInCategory: suspend (id: String?) -> Int?,
    onDeleteCategoryAndItems: (id: String) -> Unit,
    onClearItemsInCategory: (id: String?) -> Unit,
    countTasksToConvertInCategory: suspend (id: String) -> Int?,
    onConvertTasksInCategory: (id: String) -> Unit,
    hiddenCategoryVisibilityKeys: Set<String>,
    onToggleCategoryVisibility: (visibilityKey: String) -> Unit,
    spaces: List<SpaceEntity>,
    cardColor: Color = MaterialTheme.colorScheme.surface
) {
    val noCategoryVisibilityKey = NO_CATEGORY_VISIBILITY_KEY
    var editorState by remember { mutableStateOf<CategoryEditorState?>(null) }
    val shownNamesById = categories.associate { category -> category.id to shownCategoryName(category.name) }
    var categoryDeletionToConfirm by remember { mutableStateOf<CategoryDeletion?>(null) }
    var categoryClearingToConfirm by remember { mutableStateOf<CategoryClearing?>(null) }
    var categoryConversionToConfirm by remember { mutableStateOf<CategoryConversion?>(null) }
    val noItemsToClear = stringResource(Res.string.calendar_nothing_to_clear)
    val noTasksToConvert = stringResource(Res.string.calendar_no_tasks_to_convert)
    val coroutineScope = rememberCoroutineScope()

    /** Counts the events and tasks in a category, then asks before clearing them, or shows a message if there are none. */
    fun askToClearItems(categoryId: String?) {
        coroutineScope.launch {
            val itemCount = countItemsInCategory(categoryId) ?: return@launch
            if (itemCount == 0) {
                showNativeToast(noItemsToClear)
            } else {
                categoryClearingToConfirm = CategoryClearing(categoryId, categoryId?.let { shownNamesById[it] }, itemCount)
            }
        }
    }

    /** Counts the dated tasks in a category, then asks before turning them into events, or shows a message if there are none. */
    fun askToConvertTasks(categoryId: String) {
        coroutineScope.launch {
            val taskCount = countTasksToConvertInCategory(categoryId) ?: return@launch
            if (taskCount == 0) {
                showNativeToast(noTasksToConvert)
            } else {
                categoryConversionToConfirm = CategoryConversion(categoryId, shownNamesById[categoryId].orEmpty(), taskCount)
            }
        }
    }

    /** Counts the events and tasks in a category, then deletes it right away if it is empty, or asks first if it has any. */
    fun askToDelete(categoryId: String) {
        coroutineScope.launch {
            val itemCount = countItemsInCategory(categoryId) ?: return@launch
            if (itemCount == 0) {
                onDeleteCategory(categoryId)
            } else {
                categoryDeletionToConfirm = CategoryDeletion(categoryId, shownNamesById[categoryId].orEmpty(), itemCount)
            }
        }
    }

    /** Returns true when another category already has the typed name, ignoring capitals and spaces at the ends. */
    fun isNameTakenByAnotherCategory(state: CategoryEditorState?): Boolean =
        state != null && categories.any { category ->
            category.id != state.idToSave && category.name.trim().lowercase() == state.name.trim().lowercase()
        }

    /** Saves the category being edited: adds it if new, or creates or updates it under its id when the name or color changed. */
    fun performSave() {
        val state = editorState
        val trimmedName = state?.name?.trim() ?: return
        if (trimmedName.isNotEmpty() && !isNameTakenByAnotherCategory(state)) {
            val id = state.idToSave
            if (id == null) {
                onAddCategory(trimmedName, state.colorHex)
            } else {
                val savedCategory = categories.firstOrNull { it.id == id }
                val nameToSave = if (savedCategory != null && trimmedName == shownNamesById[id]) savedCategory.name else trimmedName
                val isUnchanged = savedCategory != null && nameToSave == savedCategory.name && state.colorHex == savedCategory.colorHex
                if (!isUnchanged) onUpdateCategory(id, nameToSave, state.colorHex)
            }
        }
    }

    /** Saves the category in the desktop menu and closes the menu. */
    fun saveAndCloseDesktopEditor() {
        performSave()
        editorState = null
    }

    // Saves the category on desktop once typing or picking a color pauses, creating a new one on its first save.
    LaunchedEffect(editorState) {
        if (!isDesktopPlatform || editorState?.idToSave == null) return@LaunchedEffect
        delay(EmberrDesktopMenuSaveDelay)
        performSave()
    }

    SettingsGroup(title = stringResource(Res.string.calendar_categories), cardColor = cardColor) {
        categories.forEach { category ->
            val state = editorState
            CategoryRow(
                category = category,
                isShown = isDesktopPlatform || category.id !in hiddenCategoryVisibilityKeys,
                onToggleShown = if (isDesktopPlatform) null else { { onToggleCategoryVisibility(category.id) } },
                isEditorOpen = isDesktopPlatform && state?.categoryId == category.id,
                editorState = if (state?.categoryId == category.id) state else null,
                isNameTaken = state?.categoryId == category.id && isNameTakenByAnotherCategory(state),
                onClick = {
                    editorState = CategoryEditorState(
                        categoryId = category.id,
                        name = shownNamesById[category.id] ?: category.name,
                        colorHex = category.colorHex
                    )
                },
                onDismissEditor = { saveAndCloseDesktopEditor() },
                onNameChange = { editorState = editorState?.copy(name = it) },
                onColorChange = { editorState = editorState?.copy(colorHex = it) },
                onSave = { saveAndCloseDesktopEditor() },
                onDelete = if (category.id == BIRTHDAYS_CATEGORY_ID) null else { { askToDelete(category.id); editorState = null } },
                onClearItems = if (category.id == BIRTHDAYS_CATEGORY_ID) null else { { saveAndCloseDesktopEditor(); askToClearItems(category.id) } },
                onConvertTasks = if (category.id == BIRTHDAYS_CATEGORY_ID) null else { { saveAndCloseDesktopEditor(); askToConvertTasks(category.id) } }
            )
            SettingsDivider()
        }

        VisibilityToggleRow(
            label = stringResource(Res.string.calendar_no_category_title),
            isShown = isDesktopPlatform || noCategoryVisibilityKey !in hiddenCategoryVisibilityKeys,
            onToggleShown = if (isDesktopPlatform) null else { { onToggleCategoryVisibility(noCategoryVisibilityKey) } },
            onClearItems = { askToClearItems(null) }
        )
        SettingsDivider()

        val addState = editorState
        AddCategoryRow(
            isEditorOpen = isDesktopPlatform && addState?.categoryId == null && addState != null,
            editorState = if (addState?.categoryId == null) addState else null,
            isNameTaken = addState?.categoryId == null && isNameTakenByAnotherCategory(addState),
            onClick = {
                editorState = CategoryEditorState(
                    categoryId = null,
                    name = "",
                    colorHex = CategoryPastelPalette.first(),
                    newCategoryId = if (isDesktopPlatform) newCategoryId() else null
                )
            },
            onDismissEditor = { saveAndCloseDesktopEditor() },
            onNameChange = { editorState = editorState?.copy(name = it) },
            onColorChange = { editorState = editorState?.copy(colorHex = it) },
            onSave = { saveAndCloseDesktopEditor() }
        )
    }

    if (!isDesktopPlatform) {
        SettingsGroup(title = stringResource(Res.string.calendar_tasks), cardColor = cardColor) {
            VisibilityToggleRow(
                label = stringResource(Res.string.calendar_show_tasks),
                isShown = TASKS_VISIBILITY_KEY !in hiddenCategoryVisibilityKeys,
                onToggleShown = { onToggleCategoryVisibility(TASKS_VISIBILITY_KEY) }
            )
        }
    }

    val isAnySpaceHidden = spaces.any { space -> spaceVisibilityKeyFor(space.spaceId) in hiddenCategoryVisibilityKeys }
    var keepsSpacesGroupShown by remember { mutableStateOf(false) }
    if (spaces.size >= 2 || isAnySpaceHidden) keepsSpacesGroupShown = true
    if (!isDesktopPlatform && keepsSpacesGroupShown && spaces.isNotEmpty()) {
        SettingsGroup(title = stringResource(Res.string.calendar_spaces), cardColor = cardColor) {
            spaces.forEachIndexed { index, space ->
                if (index > 0) SettingsDivider()
                val spaceVisibilityKey = spaceVisibilityKeyFor(space.spaceId)
                VisibilityToggleRow(
                    label = shownSpaceName(space.displayName.trim().ifBlank { stringResource(Res.string.calendar_untitled_space) }),
                    isShown = spaceVisibilityKey !in hiddenCategoryVisibilityKeys,
                    onToggleShown = { onToggleCategoryVisibility(spaceVisibilityKey) }
                )
            }
        }
    }

    categoryClearingToConfirm?.let { clearing ->
        ConfirmItemClearingDialog(
            clearing = clearing,
            onDismiss = { categoryClearingToConfirm = null },
            onClearItems = {
                categoryClearingToConfirm = null
                onClearItemsInCategory(clearing.categoryId)
            }
        )
    }

    categoryConversionToConfirm?.let { conversion ->
        ConfirmConvertingToEventsDialog(
            title = pluralStringResource(
                Res.plurals.calendar_convert_tasks_in_category_question,
                conversion.taskCount,
                conversion.taskCount,
                conversion.shownName
            ),
            message = stringResource(Res.string.calendar_convert_tasks_leave_notes),
            onDismiss = { categoryConversionToConfirm = null },
            onConvert = {
                categoryConversionToConfirm = null
                onConvertTasksInCategory(conversion.categoryId)
            }
        )
    }

    categoryDeletionToConfirm?.let { deletion ->
        ConfirmCategoryDeletionDialog(
            deletion = deletion,
            onDismiss = { categoryDeletionToConfirm = null },
            onDeleteCategoryOnly = {
                categoryDeletionToConfirm = null
                onDeleteCategory(deletion.categoryId)
            },
            onDeleteCategoryAndItems = {
                categoryDeletionToConfirm = null
                onDeleteCategoryAndItems(deletion.categoryId)
            }
        )
    }

    if (!isDesktopPlatform) {
        val state = editorState
        EmberrBottomSheet(
            expanded = state != null,
            onDismiss = { editorState = null },
            title = if (state?.categoryId == null) stringResource(Res.string.calendar_add_category) else stringResource(Res.string.calendar_edit_category),
            headerAction = state?.categoryId?.takeIf { id -> id != BIRTHDAYS_CATEGORY_ID }?.let { id ->
                EmberrBottomSheetAction(
                    icon = painterResource(Res.drawable.trash),
                    contentDescription = stringResource(Res.string.common_delete),
                    tint = MaterialTheme.colorScheme.error,
                    tooltip = stringResource(Res.string.calendar_delete_category),
                    closesSheet = true,
                    onClick = {
                        askToDelete(id)
                        editorState = null
                    }
                )
            }
        ) { closeAnd ->
            Column(modifier = Modifier.fillMaxWidth()) {
                if (state != null) {
                    CategoryEditor(
                        state = state,
                        isNew = state.categoryId == null,
                        isNameTaken = isNameTakenByAnotherCategory(state),
                        onNameChange = { editorState = state.copy(name = it) },
                        onColorChange = { editorState = state.copy(colorHex = it) },
                        onCancel = { closeAnd { editorState = null } },
                        onSave = { closeAnd { performSave(); editorState = null } },
                        onClearItems = state.categoryId?.takeIf { id -> id != BIRTHDAYS_CATEGORY_ID }?.let { id ->
                            { closeAnd { editorState = null; askToClearItems(id) } }
                        },
                        onConvertTasks = state.categoryId?.takeIf { id -> id != BIRTHDAYS_CATEGORY_ID }?.let { id ->
                            { closeAnd { editorState = null; askToConvertTasks(id) } }
                        }
                    )
                }
            }
        }
    }
}

/** Keeps returning the last open editor state while the menu closes, so its content doesn't vanish during the close animation. */
@Composable
private fun keepShowingWhileClosing(editorState: CategoryEditorState?): CategoryEditorState? {
    val lastOpenEditorState = remember { arrayOfNulls<CategoryEditorState>(1) }
    if (editorState != null) lastOpenEditorState[0] = editorState
    return editorState ?: lastOpenEditorState[0]
}

/** One category in the list: its show or hide dot, its name, and on desktop its edit menu, which closes on Enter or onDismissEditor. */
@Composable
private fun CategoryRow(
    category: CalendarCategory,
    isShown: Boolean,
    onToggleShown: (() -> Unit)?,
    isEditorOpen: Boolean,
    editorState: CategoryEditorState?,
    isNameTaken: Boolean,
    onClick: () -> Unit,
    onDismissEditor: () -> Unit,
    onNameChange: (String) -> Unit,
    onColorChange: (String) -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)?,
    onClearItems: (() -> Unit)?,
    onConvertTasks: (() -> Unit)?
) {
    val tapAnchor = rememberMenuTapAnchor()
    val shownEditorState = keepShowingWhileClosing(editorState)

    Box(modifier = Modifier.fillMaxWidth().menuTapAnchor(tapAnchor)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = 4.dp, end = 14.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CategoryVisibilityDot(
                color = category.colorHex.toCategoryColor(),
                isShown = isShown,
                onToggleShown = onToggleShown
            )

            Spacer(modifier = Modifier.width(6.dp))

            Text(
                text = shownCategoryName(category.name),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )

            Icon(
                painter = painterResource(Res.drawable.chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f),
                modifier = Modifier.size(18.dp)
            )
        }

        MenuAtTap(tapAnchor, menuWidth = CategoryMenuWidth) {
            EmberrDesktopMenu(
                expanded = isEditorOpen,
                onDismissRequest = onDismissEditor,
                modifier = Modifier.width(CategoryMenuWidth)
            ) {
                if (shownEditorState != null) {
                    Column(
                        modifier = Modifier.padding(EmberrDesktopMenuFieldPadding)
                    ) {
                        CategoryMenuHeader(title = stringResource(Res.string.calendar_edit_category), onDelete = onDelete)
                        CategoryEditor(
                            state = shownEditorState,
                            isNew = false,
                            isNameTaken = isNameTaken,
                            onNameChange = onNameChange,
                            onColorChange = onColorChange,
                            onSave = onSave,
                            onClearItems = onClearItems,
                            onConvertTasks = onConvertTasks,
                            showsCancelAndSave = false
                        )
                    }
                }
            }
        }
    }
}

/** A list row with a show or hide dot and a label, used for "No category", for tasks and for each space. */
@Composable
private fun VisibilityToggleRow(
    label: String,
    isShown: Boolean,
    onToggleShown: (() -> Unit)?,
    onClearItems: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onToggleShown != null) Modifier.clickable(onClick = onToggleShown) else Modifier)
            .padding(start = 4.dp, end = 14.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryVisibilityDot(
            color = MaterialTheme.colorScheme.outline,
            isShown = isShown,
            onToggleShown = onToggleShown
        )

        Spacer(modifier = Modifier.width(6.dp))

        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )

        if (onClearItems != null) {
            val clearAllLabel = stringResource(Res.string.calendar_clear_all)
            IconTooltip(text = clearAllLabel) {
                Icon(
                    painter = painterResource(Res.drawable.eraser),
                    contentDescription = clearAllLabel,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onClearItems)
                        .padding(6.dp)
                        .size(18.dp)
                )
            }
        }
    }
}

/** The area around a category's show or hide mark, which shows or hides the category when tapped. */
@Composable
private fun CategoryVisibilityDot(
    color: Color,
    isShown: Boolean,
    onToggleShown: (() -> Unit)?
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .then(
                if (onToggleShown != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onToggleShown
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        CategoryVisibilityMark(color = color, isShown = isShown)
    }
}

/** A small circle: filled with the color when shown, only an outline when hidden. */
@Composable
internal fun CategoryVisibilityMark(color: Color, isShown: Boolean) {
    Box(
        modifier = Modifier
            .size(14.dp)
            .then(
                if (isShown) Modifier.background(color, CircleShape)
                else Modifier.border(2.dp, color, CircleShape)
            )
    )
}

/** The "Add category" row, with its desktop menu that creates the category at the first pause in typing and keeps updating it. */
@Composable
private fun AddCategoryRow(
    isEditorOpen: Boolean,
    editorState: CategoryEditorState?,
    isNameTaken: Boolean,
    onClick: () -> Unit,
    onDismissEditor: () -> Unit,
    onNameChange: (String) -> Unit,
    onColorChange: (String) -> Unit,
    onSave: () -> Unit
) {
    val tapAnchor = rememberMenuTapAnchor()
    val shownEditorState = keepShowingWhileClosing(editorState)

    Box(modifier = Modifier.fillMaxWidth().menuTapAnchor(tapAnchor)) {
        SettingsActionRow(
            icon = painterResource(Res.drawable.plus),
            title = stringResource(Res.string.calendar_add_category),
            onClick = onClick
        )

        MenuAtTap(tapAnchor, menuWidth = CategoryMenuWidth) {
            EmberrDesktopMenu(
                expanded = isEditorOpen,
                onDismissRequest = onDismissEditor,
                modifier = Modifier.width(CategoryMenuWidth)
            ) {
                if (shownEditorState != null) {
                    Column(
                        modifier = Modifier.padding(EmberrDesktopMenuFieldPadding)
                    ) {
                        CategoryMenuHeader(title = stringResource(Res.string.calendar_add_category), onDelete = null)
                        CategoryEditor(
                            state = shownEditorState,
                            isNew = true,
                            isNameTaken = isNameTaken,
                            onNameChange = onNameChange,
                            onColorChange = onColorChange,
                            onSave = onSave,
                            showsCancelAndSave = false
                        )
                    }
                }
            }
        }
    }
}

/** The top of the category menu: its title and, when editing, the delete button. */
@Composable
private fun CategoryMenuHeader(
    title: String,
    onDelete: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(CategoryMenuHeaderHeight)
            .padding(horizontal = CategoryMenuContentInset),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (onDelete != null) {
            IconTooltip(text = stringResource(Res.string.calendar_delete_category)) {
                Box(
                    modifier = Modifier
                        .size(CategoryMenuHeaderHeight)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDelete
                        ),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Icon(
                        painter = painterResource(Res.drawable.trash),
                        contentDescription = stringResource(Res.string.common_delete),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(CategoryEditorSectionSpacing))
}

/** The fields for a category: its name, its color, its clear and convert buttons, and the Cancel and Save buttons unless showsCancelAndSave is off. */
@Composable
private fun CategoryEditor(
    state: CategoryEditorState,
    isNew: Boolean,
    isNameTaken: Boolean,
    onNameChange: (String) -> Unit,
    onColorChange: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit = {},
    onClearItems: (() -> Unit)? = null,
    onConvertTasks: (() -> Unit)? = null,
    showsCancelAndSave: Boolean = true
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        EmberrTextField(
            value = state.name,
            onValueChange = onNameChange,
            placeholder = stringResource(Res.string.calendar_category_name),
            modifier = Modifier.fillMaxWidth(),
            onSubmit = { if (!isNameTaken) onSave() }
        )

        if (isNameTaken) {
            Text(
                text = stringResource(Res.string.calendar_category_already_exists),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = CategoryMenuContentInset, top = CategoryEditorLabelSpacing)
            )
        }

        Text(
            text = stringResource(Res.string.calendar_color),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.padding(
                start = CategoryMenuContentInset,
                top = CategoryEditorSectionSpacing,
                bottom = CategoryEditorLabelSpacing
            )
        )
        EmberrColorSwatchRow(
            suggestedColorHexes = SuggestedCategoryColorHexes,
            colorHex = state.colorHex,
            pickerTitle = stringResource(Res.string.calendar_color),
            onColorChange = onColorChange,
            modifier = Modifier.padding(horizontal = CategoryMenuContentInset)
        )

        if (onClearItems != null) {
            EmberrButtonSecondary(
                text = stringResource(Res.string.calendar_clear_all),
                onClick = onClearItems,
                modifier = Modifier.fillMaxWidth().padding(top = CategoryEditorButtonsSpacing)
            )
        }

        if (onConvertTasks != null) {
            EmberrButtonSecondary(
                text = stringResource(Res.string.calendar_convert_tasks_to_events),
                onClick = onConvertTasks,
                modifier = Modifier.fillMaxWidth().padding(top = CategoryEditorStackedButtonsSpacing)
            )
        }

        if (showsCancelAndSave) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = CategoryEditorButtonsSpacing),
                horizontalArrangement = Arrangement.spacedBy(CategoryEditorButtonGap)
            ) {
                EmberrButtonSecondary(
                    text = stringResource(Res.string.common_cancel),
                    onClick = onCancel,
                    modifier = Modifier.weight(1f)
                )
                EmberrButtonPrimary(
                    text = if (isNew) stringResource(Res.string.calendar_add) else stringResource(Res.string.common_save),
                    onClick = onSave,
                    modifier = Modifier.weight(1f),
                    enabled = !isNameTaken
                )
            }
        }
    }
}

private class CategoryDeletion(val categoryId: String, val shownName: String, val itemCount: Int)

/** Asks whether to delete only the category or the category and all its events and tasks. */
@Composable
private fun ConfirmCategoryDeletionDialog(
    deletion: CategoryDeletion,
    onDismiss: () -> Unit,
    onDeleteCategoryOnly: () -> Unit,
    onDeleteCategoryAndItems: () -> Unit
) {
    EmberrAlertDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.calendar_delete_category_question, deletion.shownName)
    ) {
        Text(
            text = pluralStringResource(Res.plurals.calendar_items_use_category, deletion.itemCount, deletion.itemCount),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(Res.string.calendar_delete_category_notes_line),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )
        Spacer(Modifier.height(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            EmberrButtonDanger(
                text = stringResource(Res.string.calendar_delete_category_and_contents),
                onClick = onDeleteCategoryAndItems,
                modifier = Modifier.fillMaxWidth()
            )
            EmberrButtonSecondary(
                text = stringResource(Res.string.calendar_delete_category_only),
                onClick = onDeleteCategoryOnly,
                modifier = Modifier.fillMaxWidth()
            )
            EmberrButtonSecondary(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private class CategoryClearing(val categoryId: String?, val shownName: String?, val itemCount: Int)

private class CategoryConversion(val categoryId: String, val shownName: String, val taskCount: Int)

/** Asks before clearing all events and tasks in a category, or all of them without one. */
@Composable
private fun ConfirmItemClearingDialog(
    clearing: CategoryClearing,
    onDismiss: () -> Unit,
    onClearItems: () -> Unit
) {
    EmberrAlertDialog(
        onDismissRequest = onDismiss,
        title = if (clearing.shownName != null) {
            pluralStringResource(Res.plurals.calendar_clear_items_in_category_question, clearing.itemCount, clearing.itemCount, clearing.shownName)
        } else {
            pluralStringResource(Res.plurals.calendar_clear_items_without_category_question, clearing.itemCount, clearing.itemCount)
        }
    ) {
        Text(
            text = stringResource(Res.string.calendar_delete_category_notes_line),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
        )
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EmberrButtonSecondary(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            EmberrButtonDanger(
                text = stringResource(Res.string.calendar_clear),
                onClick = onClearItems,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
