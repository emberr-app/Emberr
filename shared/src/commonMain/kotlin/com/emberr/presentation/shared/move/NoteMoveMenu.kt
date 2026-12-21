// The Move to row of a note's or canvas's options menu, and the picker it opens, with notes and tables for notes.
package com.emberr.presentation.shared.move

import androidx.compose.runtime.Composable
import com.emberr.domain.move.NoteDestination
import com.emberr.domain.move.NotePlaces
import com.emberr.domain.move.NoteDestinationChoices
import com.emberr.domain.move.TableDestination
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.components_move_to_option
import emberr.shared.generated.resources.folder_input
import org.jetbrains.compose.resources.stringResource

/** Where the open note can go, how to load its places and suggestions, the tables it can go into when loadTables is given, and what to do when the person picks one. */
class NoteMoveOptions(
    val choices: NoteDestinationChoices,
    val onMoveTo: (NoteDestination) -> Unit,
    val onCopyToSpace: (NoteDestination) -> Unit,
    val loadMovePlaces: suspend () -> NotePlaces,
    val loadTables: (suspend () -> List<TableDestination>)? = null,
    val onMoveToTable: (TableDestination) -> Unit = {}
)

/** Shows the Move to row in a desktop menu. */
@Composable
fun NoteMoveDesktopMenuOption(onOpenPicker: () -> Unit) {
    EmberrDesktopMenuOption(
        label = stringResource(Res.string.components_move_to_option),
        icon = { EmberrMenuIcon(Res.drawable.folder_input) },
        onClick = onOpenPicker
    )
}

/** Shows the Move to row in a phone menu. */
@Composable
fun NoteMoveMobileMenuOption(onOpenPicker: () -> Unit) {
    EmberrMobileMenuOption(
        label = stringResource(Res.string.components_move_to_option),
        icon = { EmberrMenuIcon(Res.drawable.folder_input) },
        onClick = onOpenPicker
    )
}

/** Shows the Move to picker while expanded, copying instead when a place in another space is picked, and closes it with onDismiss. */
@Composable
fun NoteMovePicker(options: NoteMoveOptions, expanded: Boolean, onDismiss: () -> Unit) {
    NoteDestinationPicker(
        expanded = expanded,
        ownSpaceDestinations = options.choices.moveDestinations,
        otherSpaceDestinations = options.choices.otherSpaceDestinations,
        currentDestination = options.choices.currentDestination,
        onDismiss = onDismiss,
        onPick = options.onMoveTo,
        onCopyToSpace = options.onCopyToSpace,
        loadPlaces = options.loadMovePlaces,
        loadTables = options.loadTables,
        onPickTable = options.onMoveToTable
    )
}
