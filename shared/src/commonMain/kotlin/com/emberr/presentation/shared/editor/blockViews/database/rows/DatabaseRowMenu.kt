// The row menu every database view shares (Open, Select, Rename, Icon, Reposition, Duplicate, Move to, Move to trash, edited and created times), opened from a card's dots, a row's drag handle or dots, a right-click at the pointer, or a phone long press.
package com.emberr.presentation.shared.editor.blockViews.database.rows

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.activeView
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.move.NoteDestination
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopNameMenuContent
import com.emberr.presentation.shared.components.menus.MobileMenuAnchor
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import com.emberr.presentation.shared.components.sheets.NameBottomSheet
import com.emberr.presentation.shared.components.text.shownNoteTitle
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseActionsMenu
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockEditor
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuLayer
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuOption
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuSectionDivider
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuLastLabelBottomPadding
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuSectionLabel
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseOptionIcon
import com.emberr.presentation.shared.icons.DesktopIconMenuContentWithoutUploads
import com.emberr.presentation.shared.icons.PhoneIconSheetWithoutUploads
import com.emberr.presentation.shared.move.CopyToOtherSpaceDialog
import com.emberr.presentation.shared.move.NoteMoveDesktopSubmenu
import com.emberr.presentation.shared.move.NoteMoveOptions
import com.emberr.presentation.shared.move.NoteMovePicker
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.components_move_to_option
import emberr.shared.generated.resources.copy
import emberr.shared.generated.resources.database_created_at
import emberr.shared.generated.resources.database_duplicate_row
import emberr.shared.generated.resources.database_last_edited_at
import emberr.shared.generated.resources.database_move_to_trash
import emberr.shared.generated.resources.database_open
import emberr.shared.generated.resources.database_rename
import emberr.shared.generated.resources.database_rename_row
import emberr.shared.generated.resources.database_row_icon
import emberr.shared.generated.resources.database_select_row
import emberr.shared.generated.resources.emoji_smile
import emberr.shared.generated.resources.forward2
import emberr.shared.generated.resources.home_name_placeholder
import emberr.shared.generated.resources.move
import emberr.shared.generated.resources.note_reposition
import emberr.shared.generated.resources.pen
import emberr.shared.generated.resources.square_arrow_out_up_right
import emberr.shared.generated.resources.square_check
import emberr.shared.generated.resources.trash
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.shared.components.text.dateAndTimePhrase

/** Which of a row's menus is open: the actions menu, the phone rename sheet, the icon picker, the phone Move to picker or the desktop copy prompt, with the phone menu's anchor. */
@Stable
internal class DatabaseRowMenuState(val anchor: MobileMenuAnchor) {
    var showsMenu by mutableStateOf(false)
    var showsRenameSheet by mutableStateOf(false)
    var showsIconPicker by mutableStateOf(false)
    var showsMovePicker by mutableStateOf(false)
    var placeToCopyTo by mutableStateOf<NoteDestination?>(null)

    /** Returns whether the actions menu, the icon picker, the Move to picker or the copy prompt is showing. */
    fun isOpen(): Boolean = showsMenu || showsIconPicker || showsMovePicker || placeToCopyTo != null
}

/** Remembers which of a row's menus is open, with its own phone menu anchor. */
@Composable
internal fun rememberDatabaseRowMenuState(): DatabaseRowMenuState {
    val anchor = rememberMobileMenuAnchor()
    return remember { DatabaseRowMenuState(anchor) }
}

/** Shows the row menu in groups split by lines; a locked database keeps only Open and the times, and a duplicate lands after the row among [shownRowIds]. */
@Composable
internal fun DatabaseRowMenu(
    block: DatabaseBlock,
    row: DatabaseRow,
    editor: DatabaseBlockEditor,
    menuState: DatabaseRowMenuState,
    shownRowIds: List<String>,
    onOpen: () -> Unit,
    onSelect: (() -> Unit)? = null,
    canRename: Boolean = true,
    canReposition: Boolean = false,
    onReposition: () -> Unit = {}
) {
    val pageChoices by editor.pageDestinationChoices.collectAsState()
    val canMoveRow = pageChoices.moveDestinations.isNotEmpty()
    val moveOptions = NoteMoveOptions(
        choices = pageChoices,
        onMoveTo = { destination -> editor.turnRowsIntoPages(listOf(row.noteId), destination) },
        onCopyToSpace = { destination -> editor.copyRowsToSpace(listOf(row.noteId), destination) },
        loadMovePlaces = { editor.movePlaces(listOf(row.noteId)) },
        loadTables = { editor.tablesToMoveRowsTo(listOf(row.noteId)) },
        onMoveToTable = { table -> editor.moveRowsToTable(listOf(row.noteId), table) }
    )

    DatabaseActionsMenu(
        anchor = menuState.anchor,
        expanded = menuState.showsMenu,
        title = shownNoteTitle(row.title),
        onDismiss = { menuState.showsMenu = false }
    ) { closeAnd ->
        DatabaseMenuOption(
            label = stringResource(Res.string.database_open),
            icon = { DatabaseOptionIcon(Res.drawable.square_arrow_out_up_right) },
            onClick = { closeAnd(onOpen) }
        )
        if (!block.isLocked && onSelect != null) {
            DatabaseMenuOption(
                label = stringResource(Res.string.database_select_row),
                icon = { DatabaseOptionIcon(Res.drawable.square_check) },
                onClick = { closeAnd(onSelect) }
            )
        }
        if (!block.isLocked) {
            DatabaseMenuSectionDivider()
            if (canRename) {
                DatabaseRowRenameOption(
                    block = block,
                    row = row,
                    editor = editor,
                    closeMenuAnd = closeAnd,
                    onOpenRenameSheet = { menuState.showsRenameSheet = true }
                )
            }
            DatabaseMenuOption(
                label = stringResource(Res.string.database_row_icon),
                icon = { DatabaseOptionIcon(Res.drawable.emoji_smile) },
                onClick = { closeAnd { menuState.showsIconPicker = true } }
            )
            if (canReposition) {
                DatabaseMenuOption(
                    label = stringResource(Res.string.note_reposition),
                    icon = { DatabaseOptionIcon(Res.drawable.move) },
                    onClick = { closeAnd(onReposition) }
                )
            }
            DatabaseMenuSectionDivider()
            DatabaseMenuOption(
                label = stringResource(Res.string.database_duplicate_row),
                icon = { DatabaseOptionIcon(Res.drawable.copy) },
                onClick = { closeAnd { editor.duplicateRow(block.id, block.activeView().id, shownRowIds, row.noteId) } }
            )
            if (canMoveRow) {
                if (isDesktopPlatform) {
                    NoteMoveDesktopSubmenu(
                        moveOptions,
                        onCloseMenu = { menuState.showsMenu = false },
                        onPickInOtherSpace = { destination -> menuState.placeToCopyTo = destination },
                        icon = { DatabaseOptionIcon(Res.drawable.forward2) }
                    )
                } else {
                    DatabaseMenuOption(
                        label = stringResource(Res.string.components_move_to_option),
                        icon = { DatabaseOptionIcon(Res.drawable.forward2) },
                        onClick = { closeAnd { menuState.showsMovePicker = true } }
                    )
                }
            }
            DatabaseMenuOption(
                label = stringResource(Res.string.database_move_to_trash),
                icon = { DatabaseOptionIcon(Res.drawable.trash, tint = MaterialTheme.colorScheme.error) },
                labelColor = MaterialTheme.colorScheme.error,
                onClick = { closeAnd { editor.deleteRow(row.noteId) } }
            )
        }
        DatabaseMenuSectionDivider()
        DatabaseMenuSectionLabel(text = dateAndTimePhrase(Res.string.database_last_edited_at, row.lastEditedAt))
        DatabaseMenuSectionLabel(
            text = dateAndTimePhrase(Res.string.database_created_at, row.createdAt),
            phoneBottomPadding = DatabaseMenuLastLabelBottomPadding
        )
    }

    DatabaseRowIconPicker(
        expanded = menuState.showsIconPicker,
        currentIcon = row.icon,
        onDismiss = { menuState.showsIconPicker = false },
        onIconChange = { icon -> editor.setRowIcon(row.noteId, icon) }
    )

    NoteMovePicker(moveOptions, menuState.showsMovePicker, onDismiss = { menuState.showsMovePicker = false })
    CopyToOtherSpaceDialog(place = menuState.placeToCopyTo, onDismiss = { menuState.placeToCopyTo = null }, onCopy = moveOptions.onCopyToSpace)

    if (!isDesktopPlatform) {
        NameBottomSheet(
            expanded = menuState.showsRenameSheet,
            currentName = row.title,
            onDismiss = { menuState.showsRenameSheet = false },
            onConfirm = { name ->
                editor.renameRow(block.id, row.noteId, name)
                editor.finishTyping()
            },
            title = stringResource(Res.string.database_rename_row)
        )
    }
}

/** Holds [menu] at [place] in its parent, so a desktop menu opens there, such as where the row was right-clicked, instead of at the parent's corner. */
@Composable
internal fun DatabaseRowMenuAtPlace(place: IntOffset, menu: @Composable () -> Unit) {
    Box(modifier = Modifier.offset { place }.size(0.dp)) {
        menu()
    }
}

/** On phones, makes this element the place [menuState]'s menu opens over and is measured from; does nothing on desktop. */
internal fun Modifier.phoneRowMenuArea(menuState: DatabaseRowMenuState): Modifier {
    if (isDesktopPlatform) return this
    return mobileMenuArea(menuState.anchor).mobileMenuTrigger(menuState.anchor)
}

/** Tells [onPress] where in this element each mouse press lands, without taking the press from anything else. */
internal fun Modifier.reportsPressPlace(onPress: (IntOffset) -> Unit): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type != PointerEventType.Press) continue
            val press = event.changes.firstOrNull() ?: continue
            onPress(press.position.round())
        }
    }
}

/** Shows the Rename row: on desktop a side menu that saves the name as it is typed, on phones a row that opens the rename sheet. */
@Composable
private fun DatabaseRowRenameOption(
    block: DatabaseBlock,
    row: DatabaseRow,
    editor: DatabaseBlockEditor,
    closeMenuAnd: (() -> Unit) -> Unit,
    onOpenRenameSheet: () -> Unit
) {
    if (!isDesktopPlatform) {
        DatabaseMenuOption(
            label = stringResource(Res.string.database_rename),
            icon = { DatabaseOptionIcon(Res.drawable.pen) },
            onClick = { closeMenuAnd(onOpenRenameSheet) }
        )
        return
    }
    DatabaseMenuLayer(
        title = stringResource(Res.string.database_rename_row),
        showsCloseButton = false,
        anchor = { openLayer ->
            DatabaseMenuOption(label = stringResource(Res.string.database_rename), icon = { DatabaseOptionIcon(Res.drawable.pen) }, onClick = openLayer)
        }
    ) { closeLayerAnd ->
        EmberrDesktopNameMenuContent(
            title = stringResource(Res.string.database_rename_row),
            initialName = row.title,
            placeholder = stringResource(Res.string.home_name_placeholder),
            onNameSave = { name -> editor.renameRow(block.id, row.noteId, name) },
            onDone = {
                editor.finishTyping()
                closeLayerAnd { closeMenuAnd { } }
            }
        )
    }
}

/** Shows the icon picker for a row: a menu where the row's menu opened on desktop and a bottom sheet on phones, without uploads. */
@Composable
private fun DatabaseRowIconPicker(expanded: Boolean, currentIcon: String?, onDismiss: () -> Unit, onIconChange: (String?) -> Unit) {
    if (isDesktopPlatform) {
        EmberrDesktopMenu(expanded = expanded, onDismissRequest = onDismiss) {
            DesktopIconMenuContentWithoutUploads(currentIcon = currentIcon, onIconChange = onIconChange, onDismiss = onDismiss)
        }
    } else {
        PhoneIconSheetWithoutUploads(expanded = expanded, currentIcon = currentIcon, onDismiss = onDismiss, onIconChange = onIconChange)
    }
}
