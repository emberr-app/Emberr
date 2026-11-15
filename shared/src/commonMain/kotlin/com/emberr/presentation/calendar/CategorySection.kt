package com.emberr.presentation.calendar

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emberr.data.local.room.entity.SpaceEntity
import com.emberr.domain.model.CategoryPastelPalette
import com.emberr.domain.people.BIRTHDAYS_CATEGORY_ID
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.settings.SettingsActionRow
import com.emberr.presentation.settings.SettingsDivider
import com.emberr.presentation.settings.SettingsGroup
import com.emberr.presentation.shared.components.EmberrBottomSheet
import com.emberr.presentation.shared.components.EmberrBottomSheetAction
import com.emberr.presentation.shared.components.EmberrButtonPrimary
import com.emberr.presentation.shared.components.EmberrButtonSecondary
import com.emberr.presentation.shared.components.EmberrDesktopMenu
import com.emberr.presentation.shared.components.IconTooltip
import com.emberr.presentation.shared.components.MenuAtTap
import com.emberr.presentation.shared.components.menuTapAnchor
import com.emberr.presentation.shared.components.rememberMenuTapAnchor
import com.emberr.presentation.shared.components.EmberrTextField
import com.emberr.presentation.shared.components.shownCategoryName
import com.emberr.presentation.shared.components.shownSpaceName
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
import emberr.shared.generated.resources.calendar_spaces
import emberr.shared.generated.resources.calendar_untitled_space
import emberr.shared.generated.resources.chevron_right
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_delete
import emberr.shared.generated.resources.common_save
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.trash
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.emberr.presentation.shared.components.EmberrAlertDialog
import com.emberr.presentation.shared.components.EmberrShadowElevation
import com.emberr.presentation.shared.components.shrinkToFitOneLine
import org.jetbrains.compose.resources.pluralStringResource
import emberr.shared.generated.resources.calendar_delete_category_and_events
import emberr.shared.generated.resources.calendar_delete_category_notes_line
import emberr.shared.generated.resources.calendar_delete_category_only
import emberr.shared.generated.resources.calendar_delete_category_question
import emberr.shared.generated.resources.calendar_events_use_category
import com.emberr.domain.util.system.showNativeToast
import emberr.shared.generated.resources.calendar_clear
import emberr.shared.generated.resources.calendar_clear_events
import emberr.shared.generated.resources.calendar_clear_events_in_category_question
import emberr.shared.generated.resources.calendar_clear_events_without_category_question
import emberr.shared.generated.resources.calendar_no_events_to_clear
import emberr.shared.generated.resources.eraser
import androidx.compose.ui.draw.clip

private val CategoryMenuWidth = 320.dp
private val CategoryMenuHorizontalPadding = 14.dp
private val CategoryMenuVerticalPadding = 12.dp
private val CategoryMenuHeaderHeight = 32.dp
private val CategoryMenuContentInset = 6.dp
private val CategoryEditorSectionSpacing = 16.dp
private val CategoryEditorLabelSpacing = 8.dp
private val CategoryEditorButtonsSpacing = 24.dp
private val CategorySwatchSize = 26.dp
private val CategorySwatchRingRoom = 5.dp
private val SwatchBounceEasing = CubicBezierEasing(0.3f, 1.5f, 0.6f, 1f)

private data class CategoryEditorState(
    val categoryId: String?,
    val name: String,
    val colorHex: String
)

@Composable
fun CategorySection(
    categories: List<CalendarCategory>,
    onAddCategory: (name: String, colorHex: String) -> Unit,
    onUpdateCategory: (id: String, name: String, colorHex: String) -> Unit,
    onDeleteCategory: (id: String) -> Unit,
    countEventsInCategory: (id: String?, onCounted: (count: Int) -> Unit) -> Unit,
    onDeleteCategoryAndEvents: (id: String) -> Unit,
    onClearEventsInCategory: (id: String?) -> Unit,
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
    val noEventsToClear = stringResource(Res.string.calendar_no_events_to_clear)

    fun askToClearEvents(categoryId: String?) {
        countEventsInCategory(categoryId) { eventCount ->
            if (eventCount == 0) {
                showNativeToast(noEventsToClear)
            } else {
                categoryClearingToConfirm = CategoryClearing(categoryId, categoryId?.let { shownNamesById[it] }, eventCount)
            }
        }
    }

    fun askToDelete(categoryId: String) {
        countEventsInCategory(categoryId) { eventCount ->
            if (eventCount == 0) {
                onDeleteCategory(categoryId)
            } else {
                categoryDeletionToConfirm = CategoryDeletion(categoryId, shownNamesById[categoryId].orEmpty(), eventCount)
            }
        }
    }

    fun isNameTakenByAnotherCategory(state: CategoryEditorState?): Boolean =
        state != null && categories.any { category ->
            category.id != state.categoryId && category.name.trim().lowercase() == state.name.trim().lowercase()
        }

    fun performSave() {
        val state = editorState
        val trimmedName = state?.name?.trim() ?: return
        if (trimmedName.isNotEmpty() && !isNameTakenByAnotherCategory(state)) {
            val id = state.categoryId
            if (id == null) {
                onAddCategory(trimmedName, state.colorHex)
            } else {
                val savedName = categories.firstOrNull { it.id == id }?.name
                val nameToSave = if (savedName != null && trimmedName == shownNamesById[id]) savedName else trimmedName
                onUpdateCategory(id, nameToSave, state.colorHex)
            }
        }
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
                onDismissEditor = { editorState = null },
                onNameChange = { editorState = editorState?.copy(name = it) },
                onColorChange = { editorState = editorState?.copy(colorHex = it) },
                onCancel = { editorState = null },
                onSave = { performSave(); editorState = null },
                onDelete = if (category.id == BIRTHDAYS_CATEGORY_ID) null else { { askToDelete(category.id); editorState = null } },
                onClearEvents = if (category.id == BIRTHDAYS_CATEGORY_ID) null else { { askToClearEvents(category.id); editorState = null } }
            )
            SettingsDivider()
        }

        VisibilityToggleRow(
            label = stringResource(Res.string.calendar_no_category_title),
            isShown = isDesktopPlatform || noCategoryVisibilityKey !in hiddenCategoryVisibilityKeys,
            onToggleShown = if (isDesktopPlatform) null else { { onToggleCategoryVisibility(noCategoryVisibilityKey) } },
            onClearEvents = { askToClearEvents(null) }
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
                    colorHex = CategoryPastelPalette.first()
                )
            },
            onDismissEditor = { editorState = null },
            onNameChange = { editorState = editorState?.copy(name = it) },
            onColorChange = { editorState = editorState?.copy(colorHex = it) },
            onCancel = { editorState = null },
            onSave = { performSave(); editorState = null }
        )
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
        ConfirmEventClearingDialog(
            clearing = clearing,
            onDismiss = { categoryClearingToConfirm = null },
            onClearEvents = {
                categoryClearingToConfirm = null
                onClearEventsInCategory(clearing.categoryId)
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
            onDeleteCategoryAndEvents = {
                categoryDeletionToConfirm = null
                onDeleteCategoryAndEvents(deletion.categoryId)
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
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                if (state != null) {
                    CategoryEditor(
                        state = state,
                        isNew = state.categoryId == null,
                        isNameTaken = isNameTakenByAnotherCategory(state),
                        onNameChange = { editorState = state.copy(name = it) },
                        onColorChange = { editorState = state.copy(colorHex = it) },
                        onCancel = { closeAnd { editorState = null } },
                        onSave = { closeAnd { performSave(); editorState = null } },
                        onClearEvents = state.categoryId?.takeIf { id -> id != BIRTHDAYS_CATEGORY_ID }?.let { id ->
                            { closeAnd { editorState = null; askToClearEvents(id) } }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun keepShowingWhileClosing(editorState: CategoryEditorState?): CategoryEditorState? {
    val lastOpenEditorState = remember { arrayOfNulls<CategoryEditorState>(1) }
    if (editorState != null) lastOpenEditorState[0] = editorState
    return editorState ?: lastOpenEditorState[0]
}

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
    onCancel: () -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)?,
    onClearEvents: (() -> Unit)?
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
                        modifier = Modifier.padding(
                            horizontal = CategoryMenuHorizontalPadding,
                            vertical = CategoryMenuVerticalPadding
                        )
                    ) {
                        CategoryMenuHeader(title = stringResource(Res.string.calendar_edit_category), onDelete = onDelete)
                        CategoryEditor(
                            state = shownEditorState,
                            isNew = false,
                            isNameTaken = isNameTaken,
                            onNameChange = onNameChange,
                            onColorChange = onColorChange,
                            onCancel = onCancel,
                            onSave = onSave,
                            onClearEvents = onClearEvents
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VisibilityToggleRow(
    label: String,
    isShown: Boolean,
    onToggleShown: (() -> Unit)?,
    onClearEvents: (() -> Unit)? = null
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

        if (onClearEvents != null) {
            val clearEventsLabel = stringResource(Res.string.calendar_clear_events)
            IconTooltip(text = clearEventsLabel) {
                Icon(
                    painter = painterResource(Res.drawable.eraser),
                    contentDescription = clearEventsLabel,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onClearEvents)
                        .padding(6.dp)
                        .size(18.dp)
                )
            }
        }
    }
}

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

@Composable
private fun AddCategoryRow(
    isEditorOpen: Boolean,
    editorState: CategoryEditorState?,
    isNameTaken: Boolean,
    onClick: () -> Unit,
    onDismissEditor: () -> Unit,
    onNameChange: (String) -> Unit,
    onColorChange: (String) -> Unit,
    onCancel: () -> Unit,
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
                        modifier = Modifier.padding(
                            horizontal = CategoryMenuHorizontalPadding,
                            vertical = CategoryMenuVerticalPadding
                        )
                    ) {
                        CategoryMenuHeader(title = stringResource(Res.string.calendar_add_category), onDelete = null)
                        CategoryEditor(
                            state = shownEditorState,
                            isNew = true,
                            isNameTaken = isNameTaken,
                            onNameChange = onNameChange,
                            onColorChange = onColorChange,
                            onCancel = onCancel,
                            onSave = onSave
                        )
                    }
                }
            }
        }
    }
}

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

@Composable
private fun CategoryEditor(
    state: CategoryEditorState,
    isNew: Boolean,
    isNameTaken: Boolean,
    onNameChange: (String) -> Unit,
    onColorChange: (String) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    onClearEvents: (() -> Unit)? = null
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

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CategoryMenuContentInset, vertical = CategorySwatchRingRoom)
        ) {
            CategoryPastelPalette.forEach { colorHex ->
                CategoryColorSwatch(
                    color = colorHex.toCategoryColor(),
                    isSelected = colorHex == state.colorHex,
                    onClick = { onColorChange(colorHex) }
                )
            }
        }

        if (onClearEvents != null) {
            EmberrButtonSecondary(
                text = stringResource(Res.string.calendar_clear_events),
                onClick = onClearEvents,
                modifier = Modifier.fillMaxWidth().padding(top = CategoryEditorButtonsSpacing)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = CategoryEditorButtonsSpacing),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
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

@Composable
private fun CategoryColorSwatch(
    color: Color,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val circleScale by animateFloatAsState(
        targetValue = when {
            isSelected -> 0.95f
            isHovered -> 1.1f
            else -> 1f
        },
        animationSpec = tween(durationMillis = 180, easing = SwatchBounceEasing)
    )
    val selectedRingAlpha by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = tween(durationMillis = 180)
    )

    Box(
        modifier = Modifier
            .size(CategorySwatchSize)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .drawBehind {
                val circleRadius = size.minDimension / 2f * circleScale
                drawCircle(color = color, radius = circleRadius)
                drawCircle(
                    color = color.copy(alpha = selectedRingAlpha),
                    radius = circleRadius + 4.dp.toPx(),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
    )
}

private class CategoryDeletion(val categoryId: String, val shownName: String, val eventCount: Int)

@Composable
private fun ConfirmCategoryDeletionDialog(
    deletion: CategoryDeletion,
    onDismiss: () -> Unit,
    onDeleteCategoryOnly: () -> Unit,
    onDeleteCategoryAndEvents: () -> Unit
) {
    EmberrAlertDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.calendar_delete_category_question, deletion.shownName)
    ) {
        Text(
            text = pluralStringResource(Res.plurals.calendar_events_use_category, deletion.eventCount, deletion.eventCount),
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
            Button(
                onClick = onDeleteCategoryAndEvents,
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = EmberrShadowElevation.None)
            ) {
                Text(
                    text = stringResource(Res.string.calendar_delete_category_and_events),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    autoSize = shrinkToFitOneLine(MaterialTheme.typography.bodyLarge)
                )
            }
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

private class CategoryClearing(val categoryId: String?, val shownName: String?, val eventCount: Int)

@Composable
private fun ConfirmEventClearingDialog(
    clearing: CategoryClearing,
    onDismiss: () -> Unit,
    onClearEvents: () -> Unit
) {
    EmberrAlertDialog(
        onDismissRequest = onDismiss,
        title = if (clearing.shownName != null) {
            pluralStringResource(Res.plurals.calendar_clear_events_in_category_question, clearing.eventCount, clearing.eventCount, clearing.shownName)
        } else {
            pluralStringResource(Res.plurals.calendar_clear_events_without_category_question, clearing.eventCount, clearing.eventCount)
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
            Button(
                onClick = onClearEvents,
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = EmberrShadowElevation.None)
            ) {
                Text(
                    text = stringResource(Res.string.calendar_clear),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    autoSize = shrinkToFitOneLine(MaterialTheme.typography.bodyLarge)
                )
            }
        }
    }
}
