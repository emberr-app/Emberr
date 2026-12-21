// The Move to row of a note's or canvas's options menu, its desktop submenu, and the picker it opens, with notes and tables for notes.
package com.emberr.presentation.shared.move

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.emberr.domain.move.NoteDestination
import com.emberr.domain.move.NotePlaces
import com.emberr.domain.move.NoteDestinationChoices
import com.emberr.domain.move.TableDestination
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrDesktopSubmenu
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.components_move_to_option
import emberr.shared.generated.resources.forward2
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

/** Shows the Move to row in a desktop menu with the picker opening beside it; a pick closes the whole menu with onCloseMenu, and a place in another space goes to onPickInOtherSpace so the caller can ask before copying. */
@Composable
fun NoteMoveDesktopSubmenu(
    options: NoteMoveOptions,
    onCloseMenu: () -> Unit,
    onPickInOtherSpace: (NoteDestination) -> Unit,
    icon: @Composable () -> Unit = { EmberrMenuIcon(Res.drawable.forward2) }
) {
    EmberrDesktopSubmenu(
        menuWidthEstimate = NoteDestinationPickerWidth,
        anchor = { openSubmenu, _ ->
            EmberrDesktopMenuOption(
                label = stringResource(Res.string.components_move_to_option),
                icon = icon,
                onClick = openSubmenu
            )
        }
    ) { isOpen, closeSubmenu ->
        NoteDestinationPicker(
            expanded = isOpen,
            ownSpaceDestinations = options.choices.moveDestinations,
            otherSpaceDestinations = options.choices.otherSpaceDestinations,
            currentDestination = options.choices.currentDestination,
            onDismiss = closeSubmenu,
            onPick = { destination ->
                onCloseMenu()
                options.onMoveTo(destination)
            },
            onPickInOtherSpace = { destination ->
                onCloseMenu()
                onPickInOtherSpace(destination)
            },
            loadPlaces = options.loadMovePlaces,
            loadTables = options.loadTables,
            onPickTable = { table ->
                onCloseMenu()
                options.onMoveToTable(table)
            },
            showsDesktopTitle = false
        )
    }
}

/** Shows the Move to row in a phone menu. */
@Composable
fun NoteMoveMobileMenuOption(onOpenPicker: () -> Unit) {
    EmberrMobileMenuOption(
        label = stringResource(Res.string.components_move_to_option),
        icon = { EmberrMenuIcon(Res.drawable.forward2) },
        onClick = onOpenPicker
    )
}

/** Shows the Move to picker on its own while expanded, asking before copying when a place in another space is picked, and closes it with onDismiss. */
@Composable
fun NoteMovePicker(options: NoteMoveOptions, expanded: Boolean, onDismiss: () -> Unit) {
    var placeToCopyTo by remember { mutableStateOf<NoteDestination?>(null) }
    NoteDestinationPicker(
        expanded = expanded,
        ownSpaceDestinations = options.choices.moveDestinations,
        otherSpaceDestinations = options.choices.otherSpaceDestinations,
        currentDestination = options.choices.currentDestination,
        onDismiss = onDismiss,
        onPick = options.onMoveTo,
        onPickInOtherSpace = { destination -> placeToCopyTo = destination },
        loadPlaces = options.loadMovePlaces,
        loadTables = options.loadTables,
        onPickTable = options.onMoveToTable
    )
    CopyToOtherSpaceDialog(place = placeToCopyTo, onDismiss = { placeToCopyTo = null }, onCopy = options.onCopyToSpace)
}
