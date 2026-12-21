// The Move to picker: the notes' space, a few suggested places and the other spaces, with every folder, note and table found by searching, and a copy prompt for other spaces.
package com.emberr.presentation.shared.move

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import com.emberr.domain.move.NoteDestination
import com.emberr.domain.move.NotePlaces
import com.emberr.domain.move.isSpaceTopLevel
import com.emberr.domain.move.TableDestination
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuFieldPadding
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuSectionHeading
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheetOption
import com.emberr.presentation.shared.components.sheets.EmberrSearchSheetBody
import com.emberr.presentation.shared.components.text.shownFolderName
import com.emberr.presentation.shared.components.text.NoteTitleNames
import com.emberr.presentation.shared.components.text.rememberNoteTitleNames
import com.emberr.presentation.shared.components.text.shownSpaceName
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.components_nothing_matches
import emberr.shared.generated.resources.components_search_places
import emberr.shared.generated.resources.components_databases
import emberr.shared.generated.resources.components_move_to
import emberr.shared.generated.resources.components_other_spaces
import emberr.shared.generated.resources.components_suggested
import emberr.shared.generated.resources.database
import emberr.shared.generated.resources.editor_untitled_database
import emberr.shared.generated.resources.file_text
import emberr.shared.generated.resources.folder
import emberr.shared.generated.resources.planet
import org.jetbrains.compose.resources.stringResource

private val DestinationPickerWidth = 320.dp
private val DestinationPickerMaxHeight = 420.dp
private val SearchFieldBottomSpace = 6.dp
private val DestinationMessageHorizontalPadding = 20.dp
private val DestinationMessageVerticalPadding = 8.dp
private val SheetHeadingTopPadding = 12.dp
private val SectionGap = 8.dp
private const val SHEET_HEADING_ALPHA = 0.6f

/** A destination with the name it shows, in the reader's language. */
private class ShownDestination(val destination: NoteDestination, val name: String)

/** A table with the name it shows. */
private class ShownTable(val table: TableDestination, val name: String)

/** Shows the notes' space, the places loadPlaces suggests and the other spaces, or while searching every place it loads and the tables loadTables finds; a place in the notes' space calls onPick, one in another space asks first and calls onCopyToSpace. */
@Composable
fun NoteDestinationPicker(
    expanded: Boolean,
    ownSpaceDestinations: List<NoteDestination>,
    otherSpaceDestinations: List<NoteDestination>,
    currentDestination: NoteDestination?,
    onDismiss: () -> Unit,
    onPick: (NoteDestination) -> Unit,
    onCopyToSpace: (NoteDestination) -> Unit,
    loadPlaces: suspend () -> NotePlaces,
    loadTables: (suspend () -> List<TableDestination>)? = null,
    onPickTable: (TableDestination) -> Unit = {}
) {
    val loadedPlaces = rememberLoadedWhileOpen(expanded, loadPlaces)
    val everyPlace = everyPlaceOf(loadedPlaces, ownSpaceDestinations + otherSpaceDestinations)
    val ownSpaceId = ownSpaceIdOf(loadedPlaces, ownSpaceDestinations)
    val tables = rememberLoadedWhileOpen(expanded, loadTables).orEmpty()
    var searchText by remember(expanded) { mutableStateOf("") }
    var placeToCopyTo by remember { mutableStateOf<NoteDestination?>(null) }
    val searchedText = searchText.trim()
    val isSearching = searchedText.isNotEmpty()
    val spaceTopLevels = everyPlace.filter { it.isSpaceTopLevel }
    val ownSpaceRowOrMatches = if (isSearching) {
        shownDestinationsMatching(everyPlace, searchedText)
    } else {
        shownDestinationsOf(spaceTopLevels.filter { it.spaceId == ownSpaceId })
    }
    val shownSuggestions = if (isSearching) emptyList() else shownDestinationsOf(loadedPlaces?.suggestions.orEmpty())
    val shownOtherSpaces = if (isSearching) emptyList() else shownDestinationsOf(spaceTopLevels.filter { it.spaceId != ownSpaceId })
    val shownTables = if (isSearching) shownTablesMatching(tables, searchedText) else emptyList()
    val showsNothing = isSearching && ownSpaceRowOrMatches.isEmpty() && shownTables.isEmpty()
    val title = stringResource(Res.string.components_move_to)
    val suggestionsHeading = stringResource(Res.string.components_suggested)
    val otherSpacesHeading = stringResource(Res.string.components_other_spaces)
    val tablesHeading = stringResource(Res.string.components_databases)
    val noMatchMessage = stringResource(Res.string.components_nothing_matches, searchedText)
    val searchPlaceholder = stringResource(Res.string.components_search_places)

    /** Calls onPick for a place in the notes' own space, or asks before copying to a place in another space. */
    fun pick(destination: NoteDestination) {
        if (destination.spaceId == ownSpaceId) {
            onPick(destination)
        } else {
            placeToCopyTo = destination
        }
    }

    if (isDesktopPlatform) {
        EmberrDesktopMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            modifier = Modifier.width(DestinationPickerWidth).heightIn(max = DestinationPickerMaxHeight)
        ) {
            val searchFocusRequester = remember { FocusRequester() }
            // Puts the cursor in the search field when the menu opens
            LaunchedEffect(Unit) { searchFocusRequester.requestFocus() }

            /** Shows one place as a menu option that picks it and closes the menu. */
            @Composable
            fun DesktopDestinationOption(shown: ShownDestination) {
                EmberrDesktopMenuOption(
                    label = shown.name,
                    isSelected = shown.destination == currentDestination,
                    icon = { DestinationIcon(shown.destination) },
                    onClick = {
                        pick(shown.destination)
                        onDismiss()
                    }
                )
            }

            EmberrDesktopMenuSectionHeading(title)
            EmberrTextField(
                value = searchText,
                onValueChange = { searchText = it },
                placeholder = searchPlaceholder,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(EmberrDesktopMenuFieldPadding)
                    .focusRequester(searchFocusRequester)
            )
            Spacer(modifier = Modifier.height(SearchFieldBottomSpace))
            if (showsNothing) DestinationPickerMessage(noMatchMessage)
            ownSpaceRowOrMatches.forEach { shown -> DesktopDestinationOption(shown) }
            if (shownSuggestions.isNotEmpty()) DesktopSectionHeading(suggestionsHeading)
            shownSuggestions.forEach { shown -> DesktopDestinationOption(shown) }
            if (shownOtherSpaces.isNotEmpty()) DesktopSectionHeading(otherSpacesHeading)
            shownOtherSpaces.forEach { shown -> DesktopDestinationOption(shown) }
            if (shownTables.isNotEmpty()) DesktopSectionHeading(tablesHeading)
            shownTables.forEach { shown ->
                EmberrDesktopMenuOption(
                    label = shown.name,
                    icon = { EmberrMenuIcon(Res.drawable.database) },
                    onClick = {
                        onPickTable(shown.table)
                        onDismiss()
                    }
                )
            }
        }
    } else {
        EmberrBottomSheet(
            expanded = expanded,
            onDismiss = onDismiss,
            title = title,
            contentHorizontalPadding = 0.dp,
            scrollsContent = false
        ) { closeAnd ->
            /** Shows one place as a sheet option that closes the sheet and picks it. */
            @Composable
            fun SheetDestinationOption(shown: ShownDestination) {
                EmberrBottomSheetOption(
                    label = shown.name,
                    isSelected = shown.destination == currentDestination,
                    icon = { DestinationIcon(shown.destination) },
                    labelMaxLines = 1,
                    onClick = { closeAnd { pick(shown.destination) } }
                )
            }

            EmberrSearchSheetBody(
                searchText = searchText,
                onSearchTextChange = { searchText = it },
                placeholder = searchPlaceholder
            ) {
                if (showsNothing) DestinationPickerMessage(noMatchMessage)
                ownSpaceRowOrMatches.forEach { shown -> SheetDestinationOption(shown) }
                if (shownSuggestions.isNotEmpty()) SheetSectionHeading(suggestionsHeading)
                shownSuggestions.forEach { shown -> SheetDestinationOption(shown) }
                if (shownOtherSpaces.isNotEmpty()) SheetSectionHeading(otherSpacesHeading)
                shownOtherSpaces.forEach { shown -> SheetDestinationOption(shown) }
                if (shownTables.isNotEmpty()) SheetSectionHeading(tablesHeading)
                shownTables.forEach { shown ->
                    EmberrBottomSheetOption(
                        label = shown.name,
                        icon = { EmberrMenuIcon(Res.drawable.database) },
                        labelMaxLines = 1,
                        onClick = { closeAnd { onPickTable(shown.table) } }
                    )
                }
            }
        }
    }

    val askedPlace = placeToCopyTo
    if (askedPlace != null) {
        CopyToOtherSpaceDialog(
            spaceName = shownSpaceName(askedPlace.spaceName),
            onDismiss = { placeToCopyTo = null },
            onCopy = {
                placeToCopyTo = null
                onCopyToSpace(askedPlace)
            }
        )
    }
}

/** Returns every loaded place, or the given destinations while loading or when loading found nothing. */
private fun everyPlaceOf(loadedPlaces: NotePlaces?, destinations: List<NoteDestination>): List<NoteDestination> {
    if (loadedPlaces == null || loadedPlaces.destinations.isEmpty()) return destinations
    return loadedPlaces.destinations
}

/** Returns the notes' space from the loaded places, or from the first own-space destination while loading. */
private fun ownSpaceIdOf(loadedPlaces: NotePlaces?, ownSpaceDestinations: List<NoteDestination>): String? {
    if (loadedPlaces != null && loadedPlaces.ownSpaceId != null) return loadedPlaces.ownSpaceId
    return ownSpaceDestinations.firstOrNull()?.spaceId
}

/** Pairs each destination with its shown name. */
@Composable
private fun shownDestinationsOf(destinations: List<NoteDestination>): List<ShownDestination> {
    val noteTitleNames = rememberNoteTitleNames()
    return destinations.map { destination -> ShownDestination(destination, shownDestinationName(destination, noteTitleNames)) }
}

/** Keeps the places whose shown name contains searchedText, each with its shown name. */
@Composable
private fun shownDestinationsMatching(everyPlace: List<NoteDestination>, searchedText: String): List<ShownDestination> =
    shownDestinationsOf(everyPlace).filter { shown -> shown.name.contains(searchedText, ignoreCase = true) }

/** Loads a value each time the picker opens, and holds null while it is closed, still loading, or has nothing to load it from. */
@Composable
private fun <T> rememberLoadedWhileOpen(expanded: Boolean, load: (suspend () -> T)?): T? {
    val currentLoad by rememberUpdatedState(load)
    val loaded by produceState<T?>(null, expanded) {
        val loadNow = currentLoad
        value = if (expanded && loadNow != null) loadNow() else null
    }
    return loaded
}

/** Keeps the tables whose shown name contains searchedText, pairing each with that name. */
@Composable
private fun shownTablesMatching(tables: List<TableDestination>, searchedText: String): List<ShownTable> {
    val untitledName = stringResource(Res.string.editor_untitled_database)
    val matches = mutableListOf<ShownTable>()
    for (table in tables) {
        val name = table.title.ifBlank { untitledName }
        if (name.contains(searchedText, ignoreCase = true)) matches += ShownTable(table, name)
    }
    return matches
}

/** Returns the note's title, the folder's name, or the space's name for its top level. */
@Composable
private fun shownDestinationName(destination: NoteDestination, noteTitleNames: NoteTitleNames): String {
    val noteTitle = destination.noteTitle
    if (destination.noteId != null && noteTitle != null) return noteTitleNames.shown(noteTitle)
    val folderName = destination.folderName ?: return shownSpaceName(destination.spaceName)
    return shownFolderName(folderName)
}

/** Draws a space, folder or note icon. */
@Composable
private fun DestinationIcon(destination: NoteDestination) {
    val icon = when {
        destination.noteId != null -> Res.drawable.file_text
        destination.isSpaceTopLevel -> Res.drawable.planet
        else -> Res.drawable.folder
    }
    EmberrMenuIcon(icon)
}

/** Shows a desktop menu heading with a small gap above it, so each group of places stands apart. */
@Composable
private fun DesktopSectionHeading(title: String) {
    Spacer(modifier = Modifier.height(SectionGap))
    EmberrDesktopMenuSectionHeading(title)
}

/** Shows a small faded title above a group of sheet options, lined up with the faded messages and set apart from the group above. */
@Composable
private fun SheetSectionHeading(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = SHEET_HEADING_ALPHA),
        modifier = Modifier.padding(start = DestinationMessageHorizontalPadding, end = DestinationMessageHorizontalPadding, top = SheetHeadingTopPadding + SectionGap)
    )
}

/** Shows a faded line of text in place of the list, such as when no folder matches the search. */
@Composable
private fun DestinationPickerMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.outline,
        modifier = Modifier.padding(horizontal = DestinationMessageHorizontalPadding, vertical = DestinationMessageVerticalPadding)
    )
}
