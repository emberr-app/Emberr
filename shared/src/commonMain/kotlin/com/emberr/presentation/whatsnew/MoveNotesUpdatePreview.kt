// The What's New preview that opens a note's menu in the sidebar, picks Move to and drops the note into a suggested folder.
package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuFieldPadding
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuSectionHeading
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import com.emberr.presentation.shared.components.menus.LocalShowsSubmenuChevron
import com.emberr.presentation.whatsnew.shared.UPDATE_PREVIEW_POINTER_MOVE_MILLIS
import com.emberr.presentation.whatsnew.shared.UpdatePreviewBottomSheet
import com.emberr.presentation.whatsnew.shared.UpdatePreviewFrame
import com.emberr.presentation.whatsnew.shared.UpdatePreviewMenu
import com.emberr.presentation.whatsnew.shared.UpdatePreviewMenuRow
import com.emberr.presentation.whatsnew.shared.UpdatePreviewOpenNotePane
import com.emberr.presentation.whatsnew.shared.UpdatePreviewPointerPosition
import com.emberr.presentation.whatsnew.shared.UpdatePreviewScene
import com.emberr.presentation.whatsnew.shared.UpdatePreviewSheetHeader
import com.emberr.presentation.whatsnew.shared.UpdatePreviewShortPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewSidebar
import com.emberr.presentation.whatsnew.shared.UpdatePreviewSidebarFolderRow
import com.emberr.presentation.whatsnew.shared.UpdatePreviewSidebarNoteRow
import com.emberr.presentation.whatsnew.shared.UpdatePreviewSidebarSearchBar
import com.emberr.presentation.whatsnew.shared.UpdatePreviewSidebarSectionHeader
import com.emberr.presentation.whatsnew.shared.UpdatePreviewSidebarTopRow
import com.emberr.presentation.whatsnew.shared.UpdatePreviewSidebarWidth
import com.emberr.presentation.whatsnew.shared.UpdatePreviewStepPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTapPoint
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTargets
import com.emberr.presentation.whatsnew.shared.loopUpdatePreview
import com.emberr.presentation.whatsnew.shared.moveTo
import com.emberr.presentation.whatsnew.shared.updatePreviewMenuPlacedToFit
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_delete
import emberr.shared.generated.resources.components_move_to
import emberr.shared.generated.resources.components_move_to_option
import emberr.shared.generated.resources.components_search_places
import emberr.shared.generated.resources.components_suggested
import emberr.shared.generated.resources.copy
import emberr.shared.generated.resources.desktop_split_view
import emberr.shared.generated.resources.folder
import emberr.shared.generated.resources.forward2
import emberr.shared.generated.resources.home_duplicate
import emberr.shared.generated.resources.home_menu_favorite
import emberr.shared.generated.resources.home_notes
import emberr.shared.generated.resources.home_rename
import emberr.shared.generated.resources.pen
import emberr.shared.generated.resources.planet
import emberr.shared.generated.resources.saved_name_personal_space
import emberr.shared.generated.resources.sidebar
import emberr.shared.generated.resources.star_outline
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.whatsnew_preview_move_notes_packing
import emberr.shared.generated.resources.whatsnew_preview_move_notes_paris
import emberr.shared.generated.resources.whatsnew_preview_move_notes_trips
import emberr.shared.generated.resources.whatsnew_preview_move_notes_work
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private const val MOVED_NOTE_TARGET = "moved_note"
private const val MOVE_TO_ROW_TARGET = "move_to_row"
private const val NOTE_MENU_TARGET = "note_menu"
private const val TRIPS_CHOICE_TARGET = "trips_choice"
private const val NOTE_POINT_SHARE = 0.35f
private val PhoneListTopPadding = 12.dp
private val PhoneListSidePadding = 12.dp
private val MenuGap = 4.dp
private val NoteMenuWidth = 220.dp
private val PickerWidth = 320.dp
private val PickerSearchBottomSpace = 6.dp
private val PickerSectionGap = 8.dp
private val PointerRestX = 230.dp
private val PointerRestY = 400.dp

/** Loops the move steps: open the note's menu, pick Move to, pick the suggested Trips folder. */
@Composable
internal fun MoveNotesUpdatePreview() {
    val contentAlpha = remember { Animatable(0f) }
    val pointer = remember { UpdatePreviewPointerPosition() }
    val targets = remember { UpdatePreviewTargets() }
    var isPointerShown by remember { mutableStateOf(false) }
    var isNoteMenuShown by remember { mutableStateOf(false) }
    var isMoveToHighlighted by remember { mutableStateOf(false) }
    var isPickerShown by remember { mutableStateOf(false) }
    var isTripsHighlighted by remember { mutableStateOf(false) }
    var isNoteInTrips by remember { mutableStateOf(false) }
    var menuAnchor by remember { mutableStateOf(DpOffset.Zero) }
    var pickerAnchor by remember { mutableStateOf(DpOffset.Zero) }

    // Replays the preview steps forever while the preview is on screen.
    LaunchedEffect(Unit) {
        loopUpdatePreview(
            contentAlpha = contentAlpha,
            reset = {
                isNoteMenuShown = false
                isMoveToHighlighted = false
                isPickerShown = false
                isTripsHighlighted = false
                isNoteInTrips = false
                pointer.snapTo(PointerRestX, PointerRestY)
            },
            steps = {
                delay(UpdatePreviewStepPause)
                isPointerShown = true
                menuAnchor = targets.pointIn(MOVED_NOTE_TARGET, xShare = NOTE_POINT_SHARE)
                pointer.moveTo(menuAnchor)
                delay(UpdatePreviewShortPause)
                isNoteMenuShown = true
                delay(UpdatePreviewStepPause)
                pointer.moveTo(targets.pointIn(MOVE_TO_ROW_TARGET))
                isMoveToHighlighted = true
                delay(UpdatePreviewShortPause)
                pickerAnchor = besideMoveToRow(targets)
                isPickerShown = true
                if (!isDesktopPlatform) isNoteMenuShown = false
                delay(UpdatePreviewStepPause)
                pointer.moveTo(targets.pointIn(TRIPS_CHOICE_TARGET))
                isTripsHighlighted = true
                delay(UpdatePreviewStepPause)
                isPickerShown = false
                isNoteMenuShown = false
                delay(UpdatePreviewShortPause)
                isNoteInTrips = true
                pointer.moveTo(PointerRestX, PointerRestY, UPDATE_PREVIEW_POINTER_MOVE_MILLIS)
                isPointerShown = false
            }
        )
    }

    val pickerState = MovePickerState(isShown = isPickerShown, isTripsHighlighted = isTripsHighlighted)

    UpdatePreviewFrame {
        UpdatePreviewScene(contentAlpha = contentAlpha, targets = targets) {
            Row(modifier = Modifier.fillMaxSize()) {
                Sidebar(
                    isNoteInTrips = isNoteInTrips,
                    isNoteMenuOpen = isNoteMenuShown,
                    targets = targets,
                    modifier = if (isDesktopPlatform) Modifier.width(UpdatePreviewSidebarWidth) else Modifier.fillMaxWidth()
                )
                if (isDesktopPlatform) UpdatePreviewOpenNotePane(modifier = Modifier.weight(1f))
            }
            MenuAndPicker(
                menuAnchor = menuAnchor,
                pickerAnchor = pickerAnchor,
                isNoteMenuShown = isNoteMenuShown,
                isMoveToHighlighted = isMoveToHighlighted,
                pickerState = pickerState,
                targets = targets
            )
            if (!isDesktopPlatform) {
                UpdatePreviewBottomSheet(isShown = pickerState.isShown) {
                    UpdatePreviewSheetHeader(title = stringResource(Res.string.components_move_to))
                    PickerChoices(pickerState = pickerState, targets = targets)
                }
            }
            UpdatePreviewTapPoint(position = pointer, isShown = isPointerShown)
        }
    }
}

/** Where the desktop picker opens: just right of the note's menu, level with its Move to row. */
private fun besideMoveToRow(targets: UpdatePreviewTargets): DpOffset {
    val menuTopLeft = targets.topLeftOf(NOTE_MENU_TARGET)
    val moveToRowTopLeft = targets.topLeftOf(MOVE_TO_ROW_TARGET)
    return DpOffset(x = menuTopLeft.x + NoteMenuWidth + MenuGap, y = moveToRowTopLeft.y)
}

/** Whether the Move to picker is open and whether the Trips choice is under the pointer. */
private class MovePickerState(val isShown: Boolean, val isTripsHighlighted: Boolean)

/** Room around the notes list on phones, where it fills the screen below the top bar; none on desktop, where the sidebar sets its own. */
private fun phoneListPadding(): Modifier =
    if (isDesktopPlatform) Modifier else Modifier.padding(top = PhoneListTopPadding, start = PhoneListSidePadding, end = PhoneListSidePadding)

/** The sidebar's Notes section with its folders and notes, the moved note under Trips once it has moved, under the top buttons and search on desktop. */
@Composable
private fun Sidebar(isNoteInTrips: Boolean, isNoteMenuOpen: Boolean, targets: UpdatePreviewTargets, modifier: Modifier = Modifier) {
    val movedNoteTitle = stringResource(Res.string.whatsnew_preview_move_notes_paris)
    UpdatePreviewSidebar(modifier = modifier) {
        if (isDesktopPlatform) {
            UpdatePreviewSidebarTopRow()
            UpdatePreviewSidebarSearchBar()
        }
        Column(modifier = phoneListPadding()) {
            UpdatePreviewSidebarSectionHeader(title = stringResource(Res.string.home_notes))
            UpdatePreviewSidebarFolderRow(title = stringResource(Res.string.whatsnew_preview_move_notes_trips), isExpanded = isNoteInTrips)
            AnimatedVisibility(visible = isNoteInTrips, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                UpdatePreviewSidebarNoteRow(title = movedNoteTitle, level = 1)
            }
            UpdatePreviewSidebarFolderRow(title = stringResource(Res.string.whatsnew_preview_move_notes_work), isExpanded = false)
            AnimatedVisibility(visible = !isNoteInTrips, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                UpdatePreviewSidebarNoteRow(title = movedNoteTitle, isHovered = isNoteMenuOpen, modifier = targets.targetModifier(MOVED_NOTE_TARGET))
            }
            UpdatePreviewSidebarNoteRow(title = stringResource(Res.string.whatsnew_preview_move_notes_packing), isActive = true)
        }
    }
}

/** The note's menu opening at the pressed point and, on desktop, the Move to picker opening beside its Move to row, each kept inside the window. */
@Composable
private fun MenuAndPicker(
    menuAnchor: DpOffset,
    pickerAnchor: DpOffset,
    isNoteMenuShown: Boolean,
    isMoveToHighlighted: Boolean,
    pickerState: MovePickerState,
    targets: UpdatePreviewTargets
) {
    Box(modifier = Modifier.fillMaxSize()) {
        NoteMenu(
            isShown = isNoteMenuShown,
            isMoveToHighlighted = isMoveToHighlighted,
            targets = targets,
            modifier = Modifier.updatePreviewMenuPlacedToFit(menuAnchor).then(targets.targetModifier(NOTE_MENU_TARGET))
        )
        if (isDesktopPlatform) {
            UpdatePreviewMenu(
                isShown = pickerState.isShown,
                desktopWidth = PickerWidth,
                modifier = Modifier.updatePreviewMenuPlacedToFit(pickerAnchor)
            ) {
                PickerChoices(pickerState = pickerState, targets = targets)
            }
        }
    }
}

/** The note's menu: Split view, Rename, Favorite, Duplicate, Move to and Delete, like the sidebar's right-click menu. */
@Composable
private fun NoteMenu(
    isShown: Boolean,
    isMoveToHighlighted: Boolean,
    targets: UpdatePreviewTargets,
    modifier: Modifier = Modifier
) {
    UpdatePreviewMenu(isShown = isShown, desktopWidth = NoteMenuWidth, modifier = modifier) {
        if (isDesktopPlatform) {
            UpdatePreviewMenuRow(label = stringResource(Res.string.desktop_split_view), isHighlighted = false, icon = { EmberrMenuIcon(Res.drawable.sidebar) })
            EmberrDesktopMenuDivider()
        }
        UpdatePreviewMenuRow(label = stringResource(Res.string.home_rename), isHighlighted = false, icon = { EmberrMenuIcon(Res.drawable.pen) })
        UpdatePreviewMenuRow(label = stringResource(Res.string.home_menu_favorite), isHighlighted = false, icon = { EmberrMenuIcon(Res.drawable.star_outline) })
        UpdatePreviewMenuRow(label = stringResource(Res.string.home_duplicate), isHighlighted = false, icon = { EmberrMenuIcon(Res.drawable.copy) })
        Box(modifier = targets.targetModifier(MOVE_TO_ROW_TARGET)) {
            CompositionLocalProvider(LocalShowsSubmenuChevron provides isDesktopPlatform) {
                UpdatePreviewMenuRow(label = stringResource(Res.string.components_move_to_option), isHighlighted = isMoveToHighlighted, icon = { EmberrMenuIcon(Res.drawable.forward2) })
            }
        }
        EmberrDesktopMenuDivider()
        UpdatePreviewMenuRow(
            label = stringResource(Res.string.common_delete),
            isHighlighted = false,
            icon = { EmberrMenuIcon(Res.drawable.trash, tint = MaterialTheme.colorScheme.error) },
            labelColor = MaterialTheme.colorScheme.error
        )
    }
}

/** The search field's padding: the desktop menu's field padding, or none in the phone sheet, which pads its own content. */
private fun searchFieldPadding(): Modifier = if (isDesktopPlatform) Modifier.padding(EmberrDesktopMenuFieldPadding) else Modifier

/** The picker's search field, the note's own space and the suggested folders, as the desktop submenu or the phone sheet's rows. */
@Composable
private fun PickerChoices(pickerState: MovePickerState, targets: UpdatePreviewTargets) {
    EmberrTextField(
        value = "",
        onValueChange = {},
        placeholder = stringResource(Res.string.components_search_places),
        modifier = Modifier.fillMaxWidth().then(searchFieldPadding())
    )
    Spacer(modifier = Modifier.height(PickerSearchBottomSpace))
    UpdatePreviewMenuRow(label = stringResource(Res.string.saved_name_personal_space), isHighlighted = false, icon = { EmberrMenuIcon(Res.drawable.planet) })
    Spacer(modifier = Modifier.height(PickerSectionGap))
    EmberrDesktopMenuSectionHeading(title = stringResource(Res.string.components_suggested))
    Box(modifier = targets.targetModifier(TRIPS_CHOICE_TARGET)) {
        UpdatePreviewMenuRow(
            label = stringResource(Res.string.whatsnew_preview_move_notes_trips),
            isHighlighted = pickerState.isTripsHighlighted,
            icon = { EmberrMenuIcon(Res.drawable.folder) }
        )
    }
    UpdatePreviewMenuRow(label = stringResource(Res.string.whatsnew_preview_move_notes_work), isHighlighted = false, icon = { EmberrMenuIcon(Res.drawable.folder) })
}
