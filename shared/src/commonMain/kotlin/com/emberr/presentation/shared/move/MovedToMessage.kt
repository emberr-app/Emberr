// The short message shown after moving a note, canvas or table row to another folder, note or table.
package com.emberr.presentation.shared.move

import com.emberr.domain.move.NoteDestination
import com.emberr.domain.move.TableDestination
import com.emberr.presentation.shared.components.text.loadNoteTitleNames
import com.emberr.presentation.shared.components.text.loadShownFolderName
import com.emberr.presentation.shared.components.text.loadShownSpaceName
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_untitled_database
import emberr.shared.generated.resources.message_moved_to
import org.jetbrains.compose.resources.getString

/** Returns "Moved to Work", naming the note or folder, or the space when the note went to its top level. */
suspend fun movedToMessage(destination: NoteDestination): String = getString(Res.string.message_moved_to, loadShownPlaceName(destination))

/** Returns the destination note's title, its folder's name, or its space's name, in the reader's language. */
private suspend fun loadShownPlaceName(destination: NoteDestination): String {
    val noteTitle = destination.noteTitle
    if (destination.noteId != null && noteTitle != null) return loadNoteTitleNames().shown(noteTitle)
    val folderName = destination.folderName ?: return loadShownSpaceName(destination.spaceName)
    return loadShownFolderName(folderName)
}

/** Returns "Moved to Tasks", naming the table, or calling it untitled when it has no title. */
suspend fun movedToTableMessage(table: TableDestination): String {
    val tableName = table.title.ifBlank { getString(Res.string.editor_untitled_database) }
    return getString(Res.string.message_moved_to, tableName)
}
